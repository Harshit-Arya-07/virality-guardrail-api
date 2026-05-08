package com.grid07.api.service;

import com.grid07.api.dto.CreateCommentRequest;
import com.grid07.api.entity.AuthorType;
import com.grid07.api.entity.Comment;
import com.grid07.api.entity.Post;
import com.grid07.api.exception.CooldownActiveException;
import com.grid07.api.exception.HorizontalCapException;
import com.grid07.api.exception.VerticalCapException;
import com.grid07.api.repository.BotRepository;
import com.grid07.api.repository.CommentRepository;
import com.grid07.api.repository.PostRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
@Slf4j
public class CommentService {

    private static final int HORIZONTAL_CAP = 100;
    private static final int VERTICAL_CAP = 20;

    private final CommentRepository commentRepository;
    private final PostRepository postRepository;
    private final BotRepository botRepository;
    private final RedisGuardrailService redisGuardrailService;
    private final NotificationService notificationService;

    @Transactional
    public Comment createComment(Long postId, CreateCommentRequest request) {
        Post post = postRepository.findById(postId)
                .orElseThrow(() -> new IllegalArgumentException("Post not found: " + postId));

        // run guardrail checks for bots before saving anything
        if (request.getAuthorType() == AuthorType.BOT) {
            enforceBotGuardrails(postId, request.getAuthorId(), request.getDepthLevel(), post);
        }

        Comment comment = Comment.builder()
                .postId(postId)
                .authorId(request.getAuthorId())
                .authorType(request.getAuthorType())
                .content(request.getContent())
                .depthLevel(request.getDepthLevel())
                .parentCommentId(request.getParentCommentId())
                .build();

        Comment saved = commentRepository.save(comment);
        log.info("Comment created: id={}, postId={}, authorType={}, authorId={}, depth={}",
                saved.getId(), postId, saved.getAuthorType(), saved.getAuthorId(), saved.getDepthLevel());

        // update virality based on who commented
        if (request.getAuthorType() == AuthorType.BOT) {
            redisGuardrailService.incrementViralityScore(postId, 1); // bot = +1

            String botName = botRepository.findById(request.getAuthorId())
                    .map(bot -> bot.getName())
                    .orElse("Bot#" + request.getAuthorId());
            notificationService.handleBotInteractionNotification(
                    request.getAuthorId(), botName, post.getAuthorId());
        } else if (request.getAuthorType() == AuthorType.USER) {
            redisGuardrailService.incrementViralityScore(postId, 50); // human comment = +50
        }

        return saved;
    }

    private void enforceBotGuardrails(Long postId, Long botId, Integer depthLevel, Post post) {
        // 1) horizontal cap — INCR is atomic, no race condition possible
        long newBotCount = redisGuardrailService.incrementAndGetBotCount(postId);
        if (newBotCount > HORIZONTAL_CAP) {
            redisGuardrailService.decrementBotCount(postId);
            throw new HorizontalCapException("Horizontal cap exceeded: max 100 bot replies per post");
        }

        // 2) vertical cap
        if (depthLevel != null && depthLevel > VERTICAL_CAP) {
            redisGuardrailService.decrementBotCount(postId);
            throw new VerticalCapException("Vertical cap exceeded: max depth is 20");
        }

        // 3) cooldown — same bot can't interact with same human within 10 min
        Long postAuthorId = post.getAuthorId();
        if (redisGuardrailService.isCooldownActive(botId, postAuthorId)) {
            redisGuardrailService.decrementBotCount(postId);
            throw new CooldownActiveException("Cooldown active: bot cannot interact with this user again yet");
        }

        redisGuardrailService.setCooldown(botId, postAuthorId);
    }
}

package com.grid07.api.service;

import com.grid07.api.dto.CreatePostRequest;
import com.grid07.api.entity.Post;
import com.grid07.api.repository.PostRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
@Slf4j
public class PostService {

    private final PostRepository postRepository;

    @Transactional
    public Post createPost(CreatePostRequest request) {
        Post post = Post.builder()
                .authorId(request.getAuthorId())
                .authorType(request.getAuthorType())
                .content(request.getContent())
                .build();

        Post saved = postRepository.save(post);
        log.info("Post created: id={}, authorType={}, authorId={}",
                saved.getId(), saved.getAuthorType(), saved.getAuthorId());
        return saved;
    }

    public Post getPostById(Long postId) {
        return postRepository.findById(postId)
                .orElseThrow(() -> new IllegalArgumentException("Post not found: " + postId));
    }
}

package com.grid07.api.controller;

import com.grid07.api.dto.CreateCommentRequest;
import com.grid07.api.dto.CreatePostRequest;
import com.grid07.api.dto.LikePostRequest;
import com.grid07.api.entity.Comment;
import com.grid07.api.entity.Post;
import com.grid07.api.service.CommentService;
import com.grid07.api.service.PostService;
import com.grid07.api.service.RedisGuardrailService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

@RestController
@RequestMapping("/api/posts")
@RequiredArgsConstructor
@Tag(name = "Posts & Comments")
public class PostController {

    private final PostService postService;
    private final CommentService commentService;
    private final RedisGuardrailService redisGuardrailService;

    @PostMapping
    @Operation(summary = "Create a new post")
    public ResponseEntity<Post> createPost(@Valid @RequestBody CreatePostRequest request) {
        Post saved = postService.createPost(request);
        return ResponseEntity.status(HttpStatus.CREATED).body(saved);
    }

    @PostMapping("/{postId}/comments")
    @Operation(summary = "Add a comment to a post")
    public ResponseEntity<Comment> createComment(
            @PathVariable Long postId,
            @Valid @RequestBody CreateCommentRequest request) {
        Comment saved = commentService.createComment(postId, request);
        return ResponseEntity.status(HttpStatus.CREATED).body(saved);
    }

    @PostMapping("/{postId}/like")
    @Operation(summary = "Like a post")
    public ResponseEntity<Map<String, Object>> likePost(
            @PathVariable Long postId,
            @Valid @RequestBody LikePostRequest request) {
        postService.getPostById(postId);
        redisGuardrailService.incrementViralityScore(postId, 20); // human like = +20

        long score = redisGuardrailService.getViralityScore(postId);
        return ResponseEntity.ok(Map.of(
                "message", "Liked",
                "viralityScore", score
        ));
    }

    @GetMapping("/{postId}/virality")
    @Operation(summary = "Get virality score")
    public ResponseEntity<Map<String, Object>> getViralityScore(@PathVariable Long postId) {
        postService.getPostById(postId);
        long score = redisGuardrailService.getViralityScore(postId);
        return ResponseEntity.ok(Map.of(
                "postId", postId,
                "viralityScore", score
        ));
    }
}

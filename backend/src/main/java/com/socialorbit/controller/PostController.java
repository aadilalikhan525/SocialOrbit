package com.socialorbit.controller;

import com.socialorbit.dto.PostRequest;
import com.socialorbit.dto.PostResponse;
import com.socialorbit.entity.PostStatus;
import com.socialorbit.entity.User;
import com.socialorbit.service.PostService;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Locale;

@RestController
@RequestMapping("/api/posts")
public class PostController {

    private final PostService postService;

    public PostController(PostService postService) {
        this.postService = postService;
    }

    @GetMapping
    public ResponseEntity<List<PostResponse>> getPosts(
            @AuthenticationPrincipal User user,
            @RequestParam(required = false) String status) {
        PostStatus postStatus = null;
        if (status != null && !status.isBlank() && !"ALL".equalsIgnoreCase(status.trim())) {
            try {
                postStatus = PostStatus.valueOf(status.trim().toUpperCase(Locale.ROOT));
            } catch (IllegalArgumentException ignored) {}
        }
        List<PostResponse> posts = postService.getPosts(user, postStatus);
        return ResponseEntity.ok(posts);
    }

    @GetMapping("/{id}")
    public ResponseEntity<PostResponse> getPost(
            @AuthenticationPrincipal User user,
            @PathVariable Long id) {
        PostResponse post = postService.getPost(user, id);
        return ResponseEntity.ok(post);
    }

    @PostMapping
    public ResponseEntity<PostResponse> createPost(
            @AuthenticationPrincipal User user,
            @RequestBody PostRequest request) {
        PostResponse post = postService.createPost(user, request);
        return ResponseEntity.status(HttpStatus.CREATED).body(post);
    }

    @PutMapping("/{id}")
    public ResponseEntity<PostResponse> updatePost(
            @AuthenticationPrincipal User user,
            @PathVariable Long id,
            @RequestBody PostRequest request) {
        PostResponse post = postService.updatePost(user, id, request);
        return ResponseEntity.ok(post);
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> deletePost(
            @AuthenticationPrincipal User user,
            @PathVariable Long id) {
        postService.deletePost(user, id);
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/{id}/publish")
    public ResponseEntity<PostResponse> publishNow(
            @AuthenticationPrincipal User user,
            @PathVariable Long id) {
        PostResponse post = postService.publishNow(user, id);
        return ResponseEntity.ok(post);
    }

    @PostMapping("/{id}/sync-status")
    public ResponseEntity<PostResponse> syncPostStatus(
            @AuthenticationPrincipal User user,
            @PathVariable Long id) {
        PostResponse post = postService.syncPostStatus(user, id);
        return ResponseEntity.ok(post);
    }
}

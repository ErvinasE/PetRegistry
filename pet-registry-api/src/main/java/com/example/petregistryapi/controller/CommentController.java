package com.example.petregistryapi.controller;

import com.example.petregistryapi.dto.CommentDtos.CommentRequest;
import com.example.petregistryapi.dto.CommentDtos.CommentResponse;
import com.example.petregistryapi.dto.CommentDtos.EditCommentRequest;
import com.example.petregistryapi.security.AuthUser;
import com.example.petregistryapi.service.CommentService;
import com.example.petregistryapi.service.CommentService.Profile;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.net.URI;
import java.util.List;

// Public comments on the profile of a caretaker or a company (requirement 13).
@RestController
@RequestMapping("/api")
public class CommentController {

    private final CommentService commentService;

    public CommentController(CommentService commentService) {
        this.commentService = commentService;
    }

    // A tree: each top comment has "replies", which have "replies"... ?flat=true gives one list instead.
    @GetMapping("/caretakers/{id}/comments")
    public List<CommentResponse> caretakerComments(AuthUser actor, @PathVariable int id,
                                                   @RequestParam(defaultValue = "false") boolean flat) {
        return commentService.list(actor, Profile.CARETAKER, id, flat);
    }

    @GetMapping("/companies/{id}/comments")
    public List<CommentResponse> companyComments(AuthUser actor, @PathVariable int id,
                                                 @RequestParam(defaultValue = "false") boolean flat) {
        return commentService.list(actor, Profile.COMPANY, id, flat);
    }

    // parentId in the body = an answer to that comment
    @PostMapping("/caretakers/{id}/comments")
    public ResponseEntity<CommentResponse> addToCaretaker(AuthUser actor, @PathVariable int id,
                                                          @Valid @RequestBody CommentRequest body) {
        CommentResponse created = commentService.create(actor, Profile.CARETAKER, id, body);
        return ResponseEntity.created(URI.create("/api/comments/" + created.id())).body(created);
    }

    @PostMapping("/companies/{id}/comments")
    public ResponseEntity<CommentResponse> addToCompany(AuthUser actor, @PathVariable int id,
                                                        @Valid @RequestBody CommentRequest body) {
        CommentResponse created = commentService.create(actor, Profile.COMPANY, id, body);
        return ResponseEntity.created(URI.create("/api/comments/" + created.id())).body(created);
    }

    // Only the author
    @PutMapping("/comments/{id}")
    public CommentResponse edit(AuthUser actor, @PathVariable int id, @Valid @RequestBody EditCommentRequest body) {
        return commentService.edit(actor, id, body.body());
    }

    // Only an administrator. Default: hide the text, keep the answers. ?hard=true: delete the whole branch.
    @DeleteMapping("/comments/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void remove(AuthUser actor, @PathVariable int id, @RequestParam(defaultValue = "false") boolean hard) {
        commentService.remove(actor, id, hard);
    }
}

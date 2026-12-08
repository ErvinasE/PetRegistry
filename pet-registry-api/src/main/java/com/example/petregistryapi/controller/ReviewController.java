package com.example.petregistryapi.controller;

import com.example.petregistryapi.dto.ReviewRequest;
import com.example.petregistryapi.dto.ReviewResponse;
import com.example.petregistryapi.dto.ReviewTargetResponse;
import com.example.petregistryapi.security.AuthUser;
import com.example.petregistryapi.service.ReviewService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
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

@RestController
@RequestMapping("/api")
public class ReviewController {

    private final ReviewService reviewService;

    public ReviewController(ReviewService reviewService) {
        this.reviewService = reviewService;
    }

    // Reviews of one reservation (the "Atsiliepimai" list of the desktop reservation form)
    @GetMapping("/reservations/{reservationId}/reviews")
    public List<ReviewResponse> forReservation(AuthUser actor, @PathVariable int reservationId) {
        return reviewService.findByReservation(actor, reservationId);
    }

    // Who the author may review (an administrator gives authorId)
    @GetMapping("/reservations/{reservationId}/review-targets")
    public List<ReviewTargetResponse> targets(AuthUser actor, @PathVariable int reservationId,
                                              @RequestParam(required = false) Integer authorId) {
        return reviewService.targets(actor, reservationId, authorId);
    }

    @PostMapping("/reservations/{reservationId}/reviews")
    public ResponseEntity<ReviewResponse> create(AuthUser actor, @PathVariable int reservationId,
                                                 @Valid @RequestBody ReviewRequest body) {
        ReviewResponse created = reviewService.create(actor, reservationId, body);
        return ResponseEntity.created(URI.create("/api/reviews/" + created.id())).body(created);
    }

    // All reviews about a user or a company, e.g. /api/reviews?targetUserId=5
    @GetMapping("/reviews")
    public List<ReviewResponse> search(AuthUser actor,
                                       @RequestParam(required = false) Integer reservationId,
                                       @RequestParam(required = false) Integer targetUserId,
                                       @RequestParam(required = false) Integer targetCompanyId) {
        return reviewService.search(actor, reservationId, targetUserId, targetCompanyId);
    }

    @GetMapping("/reviews/{id}")
    public ReviewResponse get(AuthUser actor, @PathVariable int id) {
        return reviewService.get(actor, id);
    }

    @PutMapping("/reviews/{id}")
    public ReviewResponse update(AuthUser actor, @PathVariable int id, @Valid @RequestBody ReviewRequest body) {
        return reviewService.update(actor, id, body);
    }

    @DeleteMapping("/reviews/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(AuthUser actor, @PathVariable int id) {
        reviewService.delete(actor, id);
    }

    // Hide a review without deleting it (administrator)
    @PatchMapping("/reviews/{id}/deactivate")
    public ReviewResponse deactivate(AuthUser actor, @PathVariable int id) {
        return reviewService.deactivate(actor, id);
    }
}

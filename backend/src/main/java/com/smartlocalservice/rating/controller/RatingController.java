package com.smartlocalservice.rating.controller;

import com.smartlocalservice.common.security.CurrentUser;
import com.smartlocalservice.common.security.UserPrincipal;
import com.smartlocalservice.rating.dto.RatingRequest;
import com.smartlocalservice.rating.dto.RatingResponse;
import com.smartlocalservice.rating.service.RatingService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** lld.md §3.5 — POST /api/receiver/bookings/{id}/rating (RECEIVER role). */
@RestController
@RequestMapping("/api/receiver/bookings/{id}/rating")
@PreAuthorize("hasRole('RECEIVER')")
public class RatingController {

    private final RatingService ratingService;

    public RatingController(RatingService ratingService) {
        this.ratingService = ratingService;
    }

    @PostMapping
    public ResponseEntity<RatingResponse> rate(@CurrentUser UserPrincipal principal,
                                               @PathVariable Long id,
                                               @Valid @RequestBody RatingRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ratingService.rate(principal.id(), id, request));
    }
}

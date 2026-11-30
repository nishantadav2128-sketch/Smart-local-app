package com.smartlocalservice.provider.controller;

import com.smartlocalservice.common.dto.PageResponse;
import com.smartlocalservice.common.error.BusinessException;
import com.smartlocalservice.common.error.ErrorCode;
import com.smartlocalservice.common.security.CurrentUser;
import com.smartlocalservice.common.security.UserPrincipal;
import com.smartlocalservice.booking.dto.BookingStatusDto;
import com.smartlocalservice.provider.dto.ListingRequest;
import com.smartlocalservice.provider.dto.ListingResponse;
import com.smartlocalservice.provider.dto.ProviderBookingResponse;
import com.smartlocalservice.provider.service.ListingService;
import com.smartlocalservice.provider.service.ProviderBookingService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

/** lld.md §3.4 — provider endpoints (PROVIDER role). */
@RestController
@RequestMapping("/api/provider")
@PreAuthorize("hasRole('PROVIDER')")
public class ProviderController {

    private final ListingService listingService;
    private final ProviderBookingService providerBookingService;

    public ProviderController(ListingService listingService, ProviderBookingService providerBookingService) {
        this.listingService = listingService;
        this.providerBookingService = providerBookingService;
    }

    @PostMapping("/listings")
    public ResponseEntity<ListingResponse> createListing(@CurrentUser UserPrincipal principal,
                                                         @Valid @RequestBody ListingRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(listingService.create(principal.id(), request));
    }

    @PutMapping("/listings/{id}")
    public ResponseEntity<ListingResponse> updateListing(@CurrentUser UserPrincipal principal,
                                                         @PathVariable Long id,
                                                         @Valid @RequestBody ListingRequest request) {
        return ResponseEntity.ok(listingService.update(principal.id(), id, request));
    }

    @DeleteMapping("/listings/{id}")
    public ResponseEntity<Map<String, String>> deleteListing(@CurrentUser UserPrincipal principal,
                                                             @PathVariable Long id) {
        listingService.deactivate(principal.id(), id);
        return ResponseEntity.ok(Map.of("message", "Listing deleted"));
    }

    @GetMapping("/listings")
    public ResponseEntity<PageResponse<ListingResponse>> listListings(
            @CurrentUser UserPrincipal principal,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        return ResponseEntity.ok(listingService.listByProvider(principal.id(), page, size));
    }

    @GetMapping("/bookings")
    public ResponseEntity<PageResponse<ProviderBookingResponse>> listBookings(
            @CurrentUser UserPrincipal principal,
            @RequestParam(required = false) String status,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        return ResponseEntity.ok(providerBookingService.listBookings(principal.id(), status, page, size));
    }

    @PostMapping("/bookings/{id}/accept")
    public ResponseEntity<BookingStatusDto> accept(@CurrentUser UserPrincipal principal,
                                                   @PathVariable Long id) {
        return ResponseEntity.ok(providerBookingService.accept(principal.id(), id));
    }

@PostMapping("/bookings/{id}/reject")
    public ResponseEntity<BookingStatusDto> reject(@CurrentUser UserPrincipal principal,
                                                    @PathVariable Long id,
                                                    @RequestBody(required = false) Map<String, String> body) {
        String reason = body == null ? null : body.get("reason");
        if (reason == null || reason.trim().isEmpty()) {
            throw new BusinessException(ErrorCode.VALIDATION_ERROR, "Reject reason is required");
        }
        return ResponseEntity.ok(providerBookingService.reject(principal.id(), id, reason));
    }

    @PostMapping("/bookings/{id}/complete")
    public ResponseEntity<BookingStatusDto> complete(@CurrentUser UserPrincipal principal,
                                                     @PathVariable Long id) {
        return ResponseEntity.ok(providerBookingService.complete(principal.id(), id));
    }

    @GetMapping("/stats")
    public ResponseEntity<ProviderBookingService.ProviderStats> stats(@CurrentUser UserPrincipal principal) {
        return ResponseEntity.ok(providerBookingService.stats(principal.id()));
    }
}

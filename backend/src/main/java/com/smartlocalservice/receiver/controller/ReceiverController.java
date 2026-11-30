package com.smartlocalservice.receiver.controller;

import com.smartlocalservice.common.dto.PageResponse;
import com.smartlocalservice.common.security.CurrentUser;
import com.smartlocalservice.common.security.UserPrincipal;
import com.smartlocalservice.booking.dto.BookingStatusDto;
import com.smartlocalservice.location.service.LocationService;
import com.smartlocalservice.receiver.dto.BookingRequest;
import com.smartlocalservice.receiver.dto.BookingResponse;
import com.smartlocalservice.receiver.dto.SearchResultDto;
import com.smartlocalservice.receiver.service.ReceiverBookingService;
import com.smartlocalservice.receiver.service.SearchService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/** lld.md §3.5 — receiver endpoints (RECEIVER role). */
@RestController
@RequestMapping("/api/receiver")
@PreAuthorize("hasRole('RECEIVER')")
public class ReceiverController {

    private final SearchService searchService;
    private final ReceiverBookingService receiverBookingService;

    public ReceiverController(SearchService searchService, ReceiverBookingService receiverBookingService) {
        this.searchService = searchService;
        this.receiverBookingService = receiverBookingService;
    }

    @GetMapping("/search")
    public ResponseEntity<PageResponse<SearchResultDto>> search(
            @RequestParam String category,
            @RequestParam double lat,
            @RequestParam double lng,
            @RequestParam(required = false) Double radiusKm,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        return ResponseEntity.ok(searchService.search(category, lat, lng, radiusKm, page, size));
    }

    @PostMapping("/bookings")
    public ResponseEntity<ReceiverBookingService.BookingCreated> createBooking(
            @CurrentUser UserPrincipal principal,
            @Valid @RequestBody BookingRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(receiverBookingService.create(principal.id(), request));
    }

    @GetMapping("/bookings")
    public ResponseEntity<PageResponse<BookingResponse>> listBookings(
            @CurrentUser UserPrincipal principal,
            @RequestParam(required = false) String status,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        return ResponseEntity.ok(receiverBookingService.listBookings(principal.id(), status, page, size));
    }

    @GetMapping("/bookings/{id}")
    public ResponseEntity<BookingResponse> getBooking(@CurrentUser UserPrincipal principal,
                                                      @PathVariable Long id) {
        return ResponseEntity.ok(receiverBookingService.getBooking(principal.id(), id));
    }

    @PostMapping("/bookings/{id}/cancel")
    public ResponseEntity<BookingStatusDto> cancelBooking(@CurrentUser UserPrincipal principal,
                                                          @PathVariable Long id) {
        return ResponseEntity.ok(receiverBookingService.cancel(principal.id(), id));
    }
}

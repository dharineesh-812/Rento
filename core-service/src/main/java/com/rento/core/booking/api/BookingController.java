package com.rento.core.booking.api;

import com.rento.core.api.GlobalExceptionHandler;
import com.rento.core.api.PageResponse;
import com.rento.core.booking.service.BookingService;
import com.rento.core.security.AuthenticatedUser;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1")
public class BookingController {

    private final BookingService bookingService;

    public BookingController(BookingService bookingService) {
        this.bookingService = bookingService;
    }

    @PostMapping("/assets/{id}/pricing")
    public ResponseEntity<BookingDtos.PricingRuleResponse> createPricing(
            @AuthenticationPrincipal AuthenticatedUser actor,
            @PathVariable String id,
            @Valid @RequestBody BookingDtos.CreatePricingRuleRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(bookingService.createPricingRule(actor, id, request));
    }

    @PostMapping("/quotes")
    public ResponseEntity<BookingDtos.QuoteResponse> createQuote(
            @AuthenticationPrincipal AuthenticatedUser actor,
            @Valid @RequestBody BookingDtos.CreateQuoteRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(bookingService.createQuote(actor, request));
    }

    @PostMapping("/bookings")
    public ResponseEntity<BookingDtos.BookingResponse> createBooking(
            @AuthenticationPrincipal AuthenticatedUser actor,
            @Valid @RequestBody BookingDtos.CreateBookingRequest request,
            HttpServletRequest servletRequest) {
        return ResponseEntity.status(HttpStatus.CREATED).body(bookingService.createBooking(
                actor, request, GlobalExceptionHandler.traceId(servletRequest)));
    }

    @GetMapping("/bookings")
    public PageResponse<BookingDtos.BookingResponse> listBookings(
            @AuthenticationPrincipal AuthenticatedUser actor,
            @RequestParam(defaultValue = "RENTER") String context,
            @PageableDefault(size = 20) Pageable pageable) {
        return bookingService.list(actor, context, pageable);
    }

    @GetMapping("/bookings/{id}")
    public BookingDtos.BookingResponse getBooking(
            @AuthenticationPrincipal AuthenticatedUser actor,
            @PathVariable String id) {
        return bookingService.get(actor, id);
    }

    @PostMapping("/bookings/{id}/approve")
    public BookingDtos.BookingResponse approve(
            @AuthenticationPrincipal AuthenticatedUser actor,
            @PathVariable String id,
            HttpServletRequest servletRequest) {
        return bookingService.approve(actor, id, GlobalExceptionHandler.traceId(servletRequest));
    }

    @PostMapping("/bookings/{id}/reject")
    public BookingDtos.BookingResponse reject(
            @AuthenticationPrincipal AuthenticatedUser actor,
            @PathVariable String id,
            @RequestBody(required = false) BookingDtos.ReasonRequest request,
            HttpServletRequest servletRequest) {
        String reason = request == null ? null : request.reason();
        return bookingService.reject(actor, id, reason, GlobalExceptionHandler.traceId(servletRequest));
    }

    @PostMapping("/bookings/{id}/cancel")
    public BookingDtos.BookingResponse cancel(
            @AuthenticationPrincipal AuthenticatedUser actor,
            @PathVariable String id,
            @RequestBody(required = false) BookingDtos.ReasonRequest request,
            HttpServletRequest servletRequest) {
        String reason = request == null ? null : request.reason();
        return bookingService.cancel(actor, id, reason, GlobalExceptionHandler.traceId(servletRequest));
    }
}

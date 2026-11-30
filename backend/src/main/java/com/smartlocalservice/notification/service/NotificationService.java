package com.smartlocalservice.notification.service;

import com.smartlocalservice.notification.dto.NotificationPayload;
import org.springframework.stereotype.Service;

/**
 * Booking-event email notifications (lld.md §4.4). Thin facade over MailService
 * so domain modules depend on this service API only.
 */
@Service
public class NotificationService {

    private final MailService mailService;

    public NotificationService(MailService mailService) {
        this.mailService = mailService;
    }

    public void notifyProviderNewBooking(String providerEmail, String receiverName,
                                         String listingTitle, String address, String phone) {
        String phoneLine = (phone != null && !phone.isBlank()) ? "\nPhone: " + phone : "";
        mailService.send(new NotificationPayload(
                providerEmail,
                "Smart Local Service — new booking request",
                "You have a new booking request for \"%s\" from %s at: %s%s. Open the app to accept or reject."
                        .formatted(listingTitle, receiverName, address, phoneLine)));
    }

    public void notifyReceiverBookingAccepted(String receiverEmail, String providerName, String listingTitle) {
        mailService.send(new NotificationPayload(
                receiverEmail,
                "Smart Local Service — booking accepted",
                "%s accepted your booking for \"%s\". The provider will arrive at the agreed location."
                        .formatted(providerName, listingTitle)));
    }

    public void notifyReceiverBookingRejected(String receiverEmail, String providerName,
                                              String listingTitle, String reason) {
        String detail = (reason == null || reason.isBlank())
                ? ""
                : " Reason given: " + reason;
        mailService.send(new NotificationPayload(
                receiverEmail,
                "Smart Local Service — booking rejected",
                ("%s could not accept your booking for \"%s\".".formatted(providerName, listingTitle)) + detail));
    }

    public void notifyReceiverJobCompleted(String receiverEmail, String providerName, String listingTitle) {
        mailService.send(new NotificationPayload(
                receiverEmail,
                "Smart Local Service — job completed, rate now",
                "%s marked your booking for \"%s\" as complete. Open the app to rate the service."
                        .formatted(providerName, listingTitle)));
    }

    public void notifyProviderBookingCancelled(String providerEmail, String receiverName, String listingTitle) {
        mailService.send(new NotificationPayload(
                providerEmail,
                "Smart Local Service — booking cancelled",
                "%s cancelled their booking request for \"%s\".".formatted(receiverName, listingTitle)));
    }
}

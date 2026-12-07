package ru.coursework.booking.client.model;

import java.time.OffsetDateTime;
import java.util.UUID;

public record BookingResponse(UUID id, long slotId, String status, OffsetDateTime expiresAt) {
}

package ru.coursework.booking.client.model;

import java.time.OffsetDateTime;

public record SlotResponse(long id, OffsetDateTime startsAt, OffsetDateTime endsAt) {
}

package ru.coursework.booking.client.http;

import java.io.IOException;

public final class BookingApiException extends IOException {
    public BookingApiException(String message) {
        super(message);
    }
}

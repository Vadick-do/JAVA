package ru.coursework.booking.core.domain;

import java.nio.charset.StandardCharsets;

final class TextFields {
    private TextFields() {
    }

    static void validate(String value, String field) {
        if (value.codePoints().allMatch(character ->
                Character.isWhitespace(character) || Character.isSpaceChar(character))) {
            throw new IllegalArgumentException(field + " не может быть пустым.");
        }
        if (!StandardCharsets.UTF_8.newEncoder().canEncode(value)) {
            throw new IllegalArgumentException(field + " содержит недопустимый символ.");
        }
    }
}

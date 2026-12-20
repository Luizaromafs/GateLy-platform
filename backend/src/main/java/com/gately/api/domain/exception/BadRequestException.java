package com.gately.api.domain.exception;

import java.util.List;

public final class BadRequestException extends GatelyException {

    public BadRequestException(String message) {
        super(message);
    }

    public BadRequestException(String message, List<String> details) {
        super(message, details);
    }
}
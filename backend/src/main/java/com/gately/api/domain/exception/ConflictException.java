package com.gately.api.domain.exception;

import java.util.List;

public final class ConflictException extends GatelyException {

    public ConflictException(String message) {
        super(message);
    }

    public ConflictException(String message, List<String> details) {
        super(message, details);
    }
}
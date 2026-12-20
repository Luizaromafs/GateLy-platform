package com.gately.api.domain.exception;

import java.util.List;

public abstract sealed class GatelyException extends RuntimeException
        permits BadRequestException,
                UnauthorizedException,
                ForbiddenException,
                ResourceNotFoundException,
                ConflictException {

    private final List<String> details;

    protected GatelyException(String message) {
        this(message, List.of());
    }

    protected GatelyException(String message, List<String> details) {
        super(message);
        this.details = details == null ? List.of() : List.copyOf(details);
    }

    public List<String> getDetails() {
        return details;
    }
}
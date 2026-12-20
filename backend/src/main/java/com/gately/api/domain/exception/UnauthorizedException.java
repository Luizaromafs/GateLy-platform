package com.gately.api.domain.exception;

public final class UnauthorizedException extends GatelyException {

    public UnauthorizedException(String message) {
        super(message);
    }
}
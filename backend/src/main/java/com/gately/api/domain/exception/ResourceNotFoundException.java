package com.gately.api.domain.exception;

public final class ResourceNotFoundException extends GatelyException {

    public ResourceNotFoundException(String message) {
        super(message);
    }
}
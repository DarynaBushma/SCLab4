package org.example.sclab4.exception;

import java.util.Map;

public class DtoValidationException extends RuntimeException {

    private final Map<String, String> errors;

    public DtoValidationException(Map<String, String> errors) {
        super("DTO validation failed");
        this.errors = errors;
    }

    public Map<String, String> getErrors() {
        return errors;
    }
}

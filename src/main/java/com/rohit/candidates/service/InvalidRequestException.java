package com.rohit.candidates.service;

/** Thrown for invalid but well-formed input, such as an unsupported sort field. Maps to HTTP 400. */
public class InvalidRequestException extends RuntimeException {
    public InvalidRequestException(String message) {
        super(message);
    }
}

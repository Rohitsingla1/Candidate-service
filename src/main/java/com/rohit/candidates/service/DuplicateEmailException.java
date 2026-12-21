package com.rohit.candidates.service;

public class DuplicateEmailException extends RuntimeException {
    public DuplicateEmailException() {
        super("A candidate with this email already exists");
    }
}

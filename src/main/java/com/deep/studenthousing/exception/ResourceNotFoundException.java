package com.deep.studenthousing.exception;

/** Thrown when a record the URL points to does not exist (shown to the user as a 404 page). */
public class ResourceNotFoundException extends RuntimeException {
    public ResourceNotFoundException(String message) {
        super(message);
    }
}

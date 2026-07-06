package com.leonprieto.unir.tfe.dataset.demo.controller;

import com.leonprieto.unir.tfe.dataset.demo.catalog.DemoDatabaseNotFoundException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

@RestControllerAdvice
public class DemoApiExceptionHandler {

    @ExceptionHandler(DemoDatabaseNotFoundException.class)
    ResponseEntity<ApiError> notFound(DemoDatabaseNotFoundException ex) {
        return ResponseEntity.status(HttpStatus.NOT_FOUND).body(new ApiError(ex.getMessage()));
    }

    @ExceptionHandler(IllegalArgumentException.class)
    ResponseEntity<ApiError> badRequest(IllegalArgumentException ex) {
        return ResponseEntity.badRequest().body(new ApiError(ex.getMessage()));
    }

    record ApiError(String message) {
    }
}

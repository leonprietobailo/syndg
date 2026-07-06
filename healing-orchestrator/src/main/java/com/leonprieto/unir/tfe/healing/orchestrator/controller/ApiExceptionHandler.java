package com.leonprieto.unir.tfe.healing.orchestrator.controller;

import com.leonprieto.unir.tfe.healing.orchestrator.service.HealingRunAlreadyRunningException;
import com.leonprieto.unir.tfe.healing.orchestrator.service.HealingRunNotFoundException;
import java.util.Map;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.client.RestClientResponseException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

@RestControllerAdvice
public class ApiExceptionHandler {

    @ExceptionHandler(HealingRunAlreadyRunningException.class)
    public ResponseEntity<Map<String, Object>> conflict(HealingRunAlreadyRunningException ex) {
        return ResponseEntity.status(HttpStatus.CONFLICT)
                .body(Map.of("status", 409, "error", "Conflict", "message", ex.getMessage()));
    }

    @ExceptionHandler(HealingRunNotFoundException.class)
    public ResponseEntity<Map<String, Object>> notFound(HealingRunNotFoundException ex) {
        return ResponseEntity.status(HttpStatus.NOT_FOUND)
                .body(Map.of("status", 404, "error", "Not Found", "message", ex.getMessage()));
    }

    @ExceptionHandler(RestClientResponseException.class)
    public ResponseEntity<Map<String, Object>> upstream(RestClientResponseException ex) {
        int statusCode = ex.getStatusCode().value();
        String message = ex.getResponseBodyAsString();
        if (message == null || message.isBlank()) {
            message = ex.getMessage();
        }
        return ResponseEntity.status(ex.getStatusCode())
                .body(Map.of("status", statusCode, "error", "Dataset Service Error", "message", message));
    }

    @ExceptionHandler(RuntimeException.class)
    public ResponseEntity<Map<String, Object>> runtime(RuntimeException ex) {
        return ResponseEntity.status(HttpStatus.BAD_GATEWAY)
                .body(Map.of("status", 502, "error", "Orchestration Error", "message", ex.getMessage()));
    }
}

package com.repark.api;

import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.*;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

@RestControllerAdvice
public class ApiErrors {
    @ExceptionHandler(ResponseStatusException.class)
    public ResponseEntity<ApiDtos.ErrorBody> onStatus(ResponseStatusException e) {
        return ResponseEntity.status(e.getStatusCode()).body(new ApiDtos.ErrorBody(
            e.getReason()==null?"Request could not be completed":e.getReason()));
    }
    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<ApiDtos.ErrorBody> onInvalid(MethodArgumentNotValidException e) {
        return ResponseEntity.badRequest().body(new ApiDtos.ErrorBody("Check the fields and try again."));
    }
    @ExceptionHandler(DataIntegrityViolationException.class)
    public ResponseEntity<ApiDtos.ErrorBody> onConflict(DataIntegrityViolationException e) {
        return ResponseEntity.status(HttpStatus.CONFLICT).body(new ApiDtos.ErrorBody(
            "That space or time is no longer available. Refresh and try another."));
    }
}

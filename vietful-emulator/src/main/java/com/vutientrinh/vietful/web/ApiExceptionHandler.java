package com.vutientrinh.vietful.web;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;

@RestControllerAdvice
public class ApiExceptionHandler {
  private static final Logger log = LoggerFactory.getLogger(ApiExceptionHandler.class);

  @ExceptionHandler(ApiException.class)
  ResponseEntity<ErrorModel> handleApi(ApiException e) {
    return ResponseEntity.status(e.getStatus()).body(new ErrorModel(e.getCode(), e.getMessage()));
  }

  @ExceptionHandler({ HttpMessageNotReadableException.class, MethodArgumentTypeMismatchException.class })
  ResponseEntity<ErrorModel> handleBadInput(Exception e) {
    return ResponseEntity.badRequest().body(new ErrorModel("INVALID_REQUEST", "Malformed request: " + e.getMessage()));
  }

  @ExceptionHandler(DataIntegrityViolationException.class)
  ResponseEntity<ErrorModel> handleConflict(DataIntegrityViolationException e) {
    log.warn("Constraint violation: {}", e.getMostSpecificCause().getMessage());
    return ResponseEntity.badRequest().body(new ErrorModel("DUPLICATED", "SKU or PartnerSKU already exists"));
  }

  @ExceptionHandler(Exception.class)
  ResponseEntity<ErrorModel> handleUnexpected(Exception e) {
    log.error("Unexpected error", e);
    return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
        .body(new ErrorModel("INTERNAL_ERROR", "Unexpected server error"));
  }
}

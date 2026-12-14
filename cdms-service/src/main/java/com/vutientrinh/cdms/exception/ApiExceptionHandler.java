package com.vutientrinh.cdms.exception;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataAccessException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.transaction.TransactionException;
import org.springframework.web.bind.MissingRequestHeaderException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;

@RestControllerAdvice
public class ApiExceptionHandler {

  private static final Logger log = LoggerFactory.getLogger(ApiExceptionHandler.class);

  @ExceptionHandler(PullAlreadyRunningException.class)
  ResponseEntity<ApiError> pullRunning(PullAlreadyRunningException e) {
    return error(HttpStatus.CONFLICT, "PULL_RUNNING", e.getMessage());
  }

  @ExceptionHandler(VietfulUnavailableException.class)
  ResponseEntity<ApiError> vietfulUnavailable(VietfulUnavailableException e) {
    return error(HttpStatus.SERVICE_UNAVAILABLE, "VIETFUL_UNAVAILABLE", e.getMessage());
  }

  @ExceptionHandler(InvalidSignatureException.class)
  ResponseEntity<ApiError> invalidSignature(InvalidSignatureException e) {
    return error(HttpStatus.UNAUTHORIZED, "INVALID_SIGNATURE", e.getMessage());
  }

  @ExceptionHandler(InvalidRequestException.class)
  ResponseEntity<ApiError> invalidRequest(InvalidRequestException e) {
    return error(HttpStatus.BAD_REQUEST, "INVALID_REQUEST", e.getMessage());
  }

  @ExceptionHandler({ MissingRequestHeaderException.class, MethodArgumentTypeMismatchException.class })
  ResponseEntity<ApiError> badInput(Exception e) {
    return error(HttpStatus.BAD_REQUEST, "INVALID_REQUEST", e.getMessage());
  }

  @ExceptionHandler({ DataAccessException.class, TransactionException.class })
  ResponseEntity<ApiError> databaseUnavailable(RuntimeException e) {
    log.error("Database error while handling a request", e);
    return error(HttpStatus.SERVICE_UNAVAILABLE, "DATABASE_UNAVAILABLE", "Storage is unavailable, retry later");
  }

  private static ResponseEntity<ApiError> error(HttpStatus status, String code, String message) {
    return ResponseEntity.status(status).body(new ApiError(code, message));
  }
}

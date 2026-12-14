package com.vutientrinh.cdms.exception;

public class InvalidSignatureException extends RuntimeException {

  public InvalidSignatureException() {
    super("Missing or invalid X-Signature header");
  }
}

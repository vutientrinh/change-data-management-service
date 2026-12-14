package com.vutientrinh.cdms.exception;

public class PullAlreadyRunningException extends RuntimeException {

  public PullAlreadyRunningException() {
    super("A pull run is already in progress");
  }
}

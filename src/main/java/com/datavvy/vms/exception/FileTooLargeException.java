package com.datavvy.vms.exception;

public class FileTooLargeException extends RuntimeException {

    public FileTooLargeException(long maxSizeBytes) {
        super("Each document must be no larger than " + maxSizeBytes + " bytes");
    }
}

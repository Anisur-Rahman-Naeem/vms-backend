package com.datavvy.vms.exception;

public class DriverDocumentNotFoundException extends RuntimeException {

    public DriverDocumentNotFoundException(Long documentId) {
        super("Driver document not found with id: " + documentId);
    }
}

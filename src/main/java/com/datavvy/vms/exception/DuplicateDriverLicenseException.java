package com.datavvy.vms.exception;

public class DuplicateDriverLicenseException extends RuntimeException {

    private final String licenseNumber;

    public DuplicateDriverLicenseException(String licenseNumber) {
        super("Driver license number '" + licenseNumber + "' already exists");
        this.licenseNumber = licenseNumber;
    }

    public String getLicenseNumber() {
        return licenseNumber;
    }
}

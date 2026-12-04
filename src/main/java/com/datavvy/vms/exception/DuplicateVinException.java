package com.datavvy.vms.exception;

public class DuplicateVinException extends RuntimeException {

    private final String vin;

    public DuplicateVinException(String vin) {
        super("Vehicle with VIN '" + vin + "' already exists");
        this.vin = vin;
    }

    public String getVin() {
        return vin;
    }
}

package com.datavvy.vms.service.impl;

import com.datavvy.vms.entity.Driver;
import com.datavvy.vms.entity.Vehicle;
import com.datavvy.vms.repository.DriverRepository;

import java.util.Objects;

final class DriverVehicleAssignmentSupport {

    private DriverVehicleAssignmentSupport() {}

    static void assignDriverToVehicle(
            DriverRepository driverRepository,
            Driver driver,
            Vehicle vehicle
    ) {
        Vehicle previousVehicle = driver.getAssignedVehicle();
        if (previousVehicle != null && !sameVehicle(previousVehicle, vehicle)) {
            previousVehicle.setAssignedDriver("Unassigned");
        }

        if (vehicle == null) {
            driver.setAssignedVehicle(null);
            return;
        }

        for (Driver previouslyAssigned : driverRepository.findAllByAssignedVehicle_Id(vehicle.getId())) {
            if (!Objects.equals(previouslyAssigned.getId(), driver.getId())) {
                previouslyAssigned.setAssignedVehicle(null);
            }
        }

        driver.setAssignedVehicle(vehicle);
        vehicle.setAssignedDriver(driver.getFullName());
    }

    static void clearVehicleAssignment(DriverRepository driverRepository, Vehicle vehicle) {
        for (Driver driver : driverRepository.findAllByAssignedVehicle_Id(vehicle.getId())) {
            driver.setAssignedVehicle(null);
        }
        vehicle.setAssignedDriver("Unassigned");
    }

    private static boolean sameVehicle(Vehicle first, Vehicle second) {
        return second != null && Objects.equals(first.getId(), second.getId());
    }
}

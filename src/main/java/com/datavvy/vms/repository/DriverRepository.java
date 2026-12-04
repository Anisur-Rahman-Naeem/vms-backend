package com.datavvy.vms.repository;

import com.datavvy.vms.entity.Driver;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface DriverRepository extends JpaRepository<Driver, Long> {

    boolean existsByLicenseNumber(String licenseNumber);
    boolean existsByLicenseNumberAndIdNot(String licenseNumber, Long id);
    List<Driver> findAllByAssignedVehicle_Id(Long vehicleId);

    @Modifying
    @Query("update Driver d set d.assignedVehicle = null where d.assignedVehicle.id = :vehicleId")
    int clearVehicleAssignment(@Param("vehicleId") Long vehicleId);
}

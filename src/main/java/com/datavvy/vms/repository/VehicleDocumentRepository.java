package com.datavvy.vms.repository;

import com.datavvy.vms.entity.VehicleDocument;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface VehicleDocumentRepository extends JpaRepository<VehicleDocument, Long> {

    List<VehicleDocument> findAllByVehicle_IdOrderByIdAsc(Long vehicleId);

    Optional<VehicleDocument> findByIdAndVehicle_Id(Long documentId, Long vehicleId);
}

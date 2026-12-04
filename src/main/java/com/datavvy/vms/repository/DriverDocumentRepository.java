package com.datavvy.vms.repository;

import com.datavvy.vms.entity.DriverDocument;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface DriverDocumentRepository extends JpaRepository<DriverDocument, Long> {

    List<DriverDocument> findAllByDriver_IdOrderByIdAsc(Long driverId);

    Optional<DriverDocument> findByIdAndDriver_Id(Long documentId, Long driverId);
}

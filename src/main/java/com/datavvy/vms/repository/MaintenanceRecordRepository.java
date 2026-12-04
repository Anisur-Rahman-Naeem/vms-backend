package com.datavvy.vms.repository;

import com.datavvy.vms.entity.MaintenanceRecord;
import com.datavvy.vms.entity.MaintenanceStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.Collection;
import java.util.List;

@Repository
public interface MaintenanceRecordRepository extends JpaRepository<MaintenanceRecord, Long> {

    List<MaintenanceRecord> findAllByOrderByDueDateAsc();

    List<MaintenanceRecord> findAllByStatusInOrderByDueDateAsc(
            Collection<MaintenanceStatus> statuses
    );
}

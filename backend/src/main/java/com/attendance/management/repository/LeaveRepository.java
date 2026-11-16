package com.attendance.management.repository;

import com.attendance.management.entity.LeaveRecord;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

/**
 * Read-only repository for leave requests. No save, delete or update
 * operation is exposed by the service layer.
 */
@Repository
public interface LeaveRepository extends JpaRepository<LeaveRecord, String> {
}

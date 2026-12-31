package com.attendance.management.repository;

import com.attendance.management.entity.SupplyRequest;
import org.springframework.data.jpa.repository.JpaRepository;

public interface SupplyRequestRepository extends JpaRepository<SupplyRequest, Long> {
}

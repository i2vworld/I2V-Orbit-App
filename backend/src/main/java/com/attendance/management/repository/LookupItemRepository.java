package com.attendance.management.repository;

import com.attendance.management.entity.LookupItem;
import org.springframework.data.jpa.repository.JpaRepository;

public interface LookupItemRepository extends JpaRepository<LookupItem, String> {
}

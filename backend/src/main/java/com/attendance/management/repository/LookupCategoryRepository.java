package com.attendance.management.repository;

import com.attendance.management.entity.LookupCategory;
import org.springframework.data.jpa.repository.JpaRepository;

public interface LookupCategoryRepository extends JpaRepository<LookupCategory, String> {
}

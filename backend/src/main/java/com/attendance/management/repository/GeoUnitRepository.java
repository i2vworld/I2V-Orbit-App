package com.attendance.management.repository;

import com.attendance.management.entity.GeoUnit;
import org.springframework.data.jpa.repository.JpaRepository;

public interface GeoUnitRepository extends JpaRepository<GeoUnit, String> {
}

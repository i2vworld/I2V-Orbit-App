package com.attendance.management.repository;

import com.attendance.management.entity.GeoTerritory;
import org.springframework.data.jpa.repository.JpaRepository;

public interface GeoTerritoryRepository extends JpaRepository<GeoTerritory, String> {
}

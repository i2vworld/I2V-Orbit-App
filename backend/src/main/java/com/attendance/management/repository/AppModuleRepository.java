package com.attendance.management.repository;

import com.attendance.management.entity.AppModule;
import org.springframework.data.jpa.repository.JpaRepository;

public interface AppModuleRepository extends JpaRepository<AppModule, String> {
}

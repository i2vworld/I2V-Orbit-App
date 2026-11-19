package com.attendance.management.controller;

import com.attendance.management.dto.AttendanceUserRoleDto;
import com.attendance.management.service.AttendanceUserRoleService;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/** Read-only role lookup used by the Attendance employee table. */
@RestController
@RequestMapping("/api/attendance/user-roles")
public class AttendanceUserRoleController {

    private final AttendanceUserRoleService service;

    public AttendanceUserRoleController(AttendanceUserRoleService service) {
        this.service = service;
    }

    @GetMapping
    public List<AttendanceUserRoleDto> roles() {
        return service.getRoles();
    }
}

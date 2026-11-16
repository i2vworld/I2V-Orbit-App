package com.attendance.management.controller;

import com.attendance.management.dto.UserRowDto;
import com.attendance.management.service.UserDirectoryService;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * Read-only user directory for the Admin pages.
 */
@RestController
@RequestMapping("/api/attendance")
public class UserDirectoryController {

    private final UserDirectoryService userDirectoryService;

    public UserDirectoryController(UserDirectoryService userDirectoryService) {
        this.userDirectoryService = userDirectoryService;
    }

    @GetMapping("/users")
    public List<UserRowDto> users() {
        return userDirectoryService.getUsers();
    }
}

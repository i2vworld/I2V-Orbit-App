package com.attendance.management.controller;

import com.attendance.management.dto.AttendanceUserRoleDto;
import com.attendance.management.service.AttendanceUserRoleService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.util.List;

import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(AttendanceUserRoleController.class)
class AttendanceUserRoleControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private AttendanceUserRoleService service;

    @Test
    void returnsMinimalRoleMappingFromUserDetails() throws Exception {
        when(service.getRoles()).thenReturn(List.of(
                new AttendanceUserRoleDto("I00387", "Head Office")));

        mockMvc.perform(get("/api/attendance/user-roles"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].userId").value("I00387"))
                .andExpect(jsonPath("$[0].roleName").value("Head Office"))
                .andExpect(jsonPath("$[0].password").doesNotExist());
    }
}

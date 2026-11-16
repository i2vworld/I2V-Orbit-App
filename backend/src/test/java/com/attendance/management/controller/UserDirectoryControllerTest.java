package com.attendance.management.controller;

import com.attendance.management.dto.UserRowDto;
import com.attendance.management.service.UserDirectoryService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.time.LocalDate;
import java.util.List;

import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(UserDirectoryController.class)
class UserDirectoryControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private UserDirectoryService userDirectoryService;

    @Test
    void usersReturnsTheEmployeeDirectory() throws Exception {
        when(userDirectoryService.getUsers()).thenReturn(List.of(
                new UserRowDto(
                        "1WZ013",
                        "Ravi Kumar",
                        "INDIA",
                        "West 1",
                        "Nashik",
                        LocalDate.of(2026, 9, 1),
                        LocalDate.of(2026, 9, 29),
                        5)));

        mockMvc.perform(get("/api/attendance/users"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].userId").value("1WZ013"))
                .andExpect(jsonPath("$[0].employeeName").value("Ravi Kumar"))
                .andExpect(jsonPath("$[0].unitName").value("West 1"))
                .andExpect(jsonPath("$[0].squadName").value("Nashik"))
                .andExpect(jsonPath("$[0].firstDate").value("2026-09-01"))
                .andExpect(jsonPath("$[0].lastDate").value("2026-09-29"))
                .andExpect(jsonPath("$[0].recordCount").value(5));
    }
}

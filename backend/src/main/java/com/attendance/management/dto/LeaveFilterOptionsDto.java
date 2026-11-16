package com.attendance.management.dto;

import java.util.List;

public record LeaveFilterOptionsDto(
        List<String> units,
        List<String> squads,
        List<String> territories,
        List<String> fots,
        List<String> roles,
        List<String> purposes
) {
}

package com.attendance.management.dto;

import java.util.List;

public record NightHaltFilterOptionsDto(
        List<String> squads,
        List<String> territories,
        List<String> fots
) {
}

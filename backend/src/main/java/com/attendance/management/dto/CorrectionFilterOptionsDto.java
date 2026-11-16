package com.attendance.management.dto;

import java.util.List;

public record CorrectionFilterOptionsDto(
        List<String> squads,
        List<String> territories,
        List<String> fots
) {
}

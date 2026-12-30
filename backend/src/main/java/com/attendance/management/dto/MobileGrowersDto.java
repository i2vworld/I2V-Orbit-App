package com.attendance.management.dto;

import java.util.List;

/** DTOs for the mobile Growers directory (FT0007). */
public final class MobileGrowersDto {

    private MobileGrowersDto() {
    }

    public record GrowerRow(
            String id,
            String name,
            String mobile,
            String village,
            String crop,
            String brand,
            long demoCount,
            String lastDemoDate) {
    }

    public record GrowerPage(List<GrowerRow> content) {
    }
}

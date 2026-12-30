package com.attendance.management.dto;

/** DTOs for the admin-configurable expense add/edit window. */
public final class ExpenseWindowDto {

    private ExpenseWindowDto() {
    }

    public record Settings(int addWindowDays, int editWindowDays) {
    }

    public record UpdateRequest(Integer addWindowDays, Integer editWindowDays) {
    }
}

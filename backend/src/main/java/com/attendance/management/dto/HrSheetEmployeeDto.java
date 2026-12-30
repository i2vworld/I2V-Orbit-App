package com.attendance.management.dto;

import java.time.LocalDate;
import java.util.List;

/**
 * One employee row in the HR monthly attendance sheet.
 *
 * dailyStatuses is aligned with {@link HrAttendanceSheetDto#days()} and uses:
 * P (present/full day/started work), H (half day), A (absent), L (approved
 * leave), OFF (weekly off Sunday with no attendance), NM (no attendance entry
 * recorded) or blank for an unrecognised legacy status.
 */
public record HrSheetEmployeeDto(
        String userId,
        String greytHR,
        String employeeName,
        LocalDate dateOfJoining,
        String unitName,
        String squadName,
        String territoryName,
        String fotName,
        String role,
        String employeeStatus,
        LocalDate dateOfResignOrBreak,
        List<String> dailyStatuses,
        int presentDays,
        int fullDays,
        int halfDays,
        int absentDays,
        int approvedLeaves,
        int payableDays,
        int nightHalts,
        double travelledKms
) {
}

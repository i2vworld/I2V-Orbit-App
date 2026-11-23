package com.attendance.management.service;

import java.util.List;

/** Published after an Admin user record is added or edited. */
public record UserChangeEvent(
        String action,
        String name,
        String userName,
        List<String> changes
) {
    public UserChangeEvent {
        changes = changes == null ? List.of() : List.copyOf(changes);
    }
}

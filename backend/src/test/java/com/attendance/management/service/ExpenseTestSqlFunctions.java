package com.attendance.management.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;

/** H2 SQL aliases used by the expense test schema to emulate ISJSON / JSON_VALUE. */
public final class ExpenseTestSqlFunctions {

    private static final ObjectMapper MAPPER = new ObjectMapper();

    private ExpenseTestSqlFunctions() {
    }

    public static int isJson(String value) {
        if (value == null || value.isBlank()) {
            return 0;
        }
        try {
            return MAPPER.readTree(value) != null ? 1 : 0;
        } catch (Exception ex) {
            return 0;
        }
    }

    public static String jsonValue(String json, String path) {
        if (json == null || json.isBlank()) {
            return null;
        }
        try {
            JsonNode node = MAPPER.readTree(json);
            if (node == null) {
                return null;
            }
            String field = path == null ? "" : path;
            if (field.startsWith("$.")) {
                field = field.substring(2);
            }
            JsonNode value = node.get(field);
            if (value == null || value.isNull()) {
                return null;
            }
            return value.isTextual() ? value.asText() : value.toString();
        } catch (Exception ex) {
            return null;
        }
    }
}

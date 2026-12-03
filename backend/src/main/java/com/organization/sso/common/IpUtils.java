package com.organization.sso.common;

import jakarta.servlet.http.HttpServletRequest;

public final class IpUtils {

    private IpUtils() {
    }

    public static String clientIp(HttpServletRequest request) {
        if (request == null) {
            return "unknown";
        }
        String remote = request.getRemoteAddr();
        return remote == null || remote.isBlank() ? "unknown" : remote.trim();
    }

    public static String mask(String ip) {
        if (ip == null || ip.isBlank() || "unknown".equals(ip)) {
            return "unknown";
        }
        if (ip.contains(".")) {
            String[] parts = ip.split("\\.");
            if (parts.length == 4) {
                return parts[0] + "." + parts[1] + "." + parts[2] + ".0";
            }
        }
        if (ip.contains(":")) {
            int index = ip.lastIndexOf(':');
            if (index > 0) {
                return ip.substring(0, index) + ":*";
            }
        }
        return "masked";
    }

    public static String userAgent(HttpServletRequest request) {
        if (request == null) {
            return "";
        }
        String agent = request.getHeader("User-Agent");
        if (agent == null) {
            return "";
        }
        String trimmed = agent.trim();
        return trimmed.length() > 500 ? trimmed.substring(0, 500) : trimmed;
    }
}

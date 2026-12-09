package com.sitespend.common;

import jakarta.servlet.http.HttpServletRequest;

/**
 * Client address behind CloudFront and the load balancer. CloudFront appends the viewer address to
 * X-Forwarded-For and the load balancer appends CloudFront's, so the viewer is the second-to-last entry.
 * Entries a client sends itself sit further left and are ignored.
 */
public final class ClientIp {

    private ClientIp() {
    }

    public static String of(HttpServletRequest request) {
        String xff = request.getHeader("X-Forwarded-For");
        if (xff == null || xff.isBlank()) {
            return request.getRemoteAddr();
        }
        String[] parts = xff.split(",");
        int index = parts.length >= 2 ? parts.length - 2 : 0;
        return parts[index].trim();
    }
}

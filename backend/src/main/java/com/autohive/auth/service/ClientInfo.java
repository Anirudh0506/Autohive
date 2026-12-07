package com.autohive.auth.service;

import jakarta.servlet.http.HttpServletRequest;

public record ClientInfo(String ip, String userAgent) {

    public static ClientInfo from(HttpServletRequest req) {
        String ua = req.getHeader("User-Agent");
        if (ua != null && ua.length() > 255) {
            ua = ua.substring(0, 255);
        }
        return new ClientInfo(req.getRemoteAddr(), ua);
    }
}

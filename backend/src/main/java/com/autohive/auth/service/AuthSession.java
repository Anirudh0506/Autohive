package com.autohive.auth.service;

import com.autohive.auth.dto.AuthResponse;
import java.time.Duration;

/** Result of establishing a session: JSON body for the client plus the raw refresh token for the cookie. */
public record AuthSession(AuthResponse body, String refreshToken, Duration refreshTtl) {}

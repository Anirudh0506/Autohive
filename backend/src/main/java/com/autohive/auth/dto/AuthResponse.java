package com.autohive.auth.dto;

import com.autohive.users.dto.UserDto;

public record AuthResponse(String accessToken, String tokenType, long expiresIn, UserDto user) {}

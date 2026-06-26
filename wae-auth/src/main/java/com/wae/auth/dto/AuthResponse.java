package com.wae.auth.dto;

public record AuthResponse(String token, String email, String role) {}

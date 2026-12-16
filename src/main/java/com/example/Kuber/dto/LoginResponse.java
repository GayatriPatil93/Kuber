package com.example.Kuber.dto;

public record LoginResponse(String token, String tokenType, long expiresInSeconds) {
}

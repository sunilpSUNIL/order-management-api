package com.portfolio.orders.auth;

public record TokenResponse(String accessToken, String tokenType, long expiresIn) {
}

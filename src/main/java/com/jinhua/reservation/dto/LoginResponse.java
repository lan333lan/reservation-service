package com.jinhua.reservation.dto;

public record LoginResponse(String token, Long userId, String username, String role) {
}

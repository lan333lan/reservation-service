package com.jinhua.reservation.dto;

import java.time.LocalDateTime;

public record ReservationView(
        Long id,
        Long resourceId,
        String resourceName,
        LocalDateTime startAt,
        LocalDateTime endAt,
        String status,
        LocalDateTime createdAt) {
}

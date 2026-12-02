package com.jinhua.reservation.dto;

import java.time.LocalTime;

public record ResourceView(
        Long id,
        String name,
        String type,
        String location,
        Integer slotMinutes,
        LocalTime openTime,
        LocalTime closeTime) {
}

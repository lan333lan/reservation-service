package com.jinhua.reservation.dto;

import java.time.LocalDateTime;

public record SlotView(LocalDateTime start, LocalDateTime end, boolean available) {
}

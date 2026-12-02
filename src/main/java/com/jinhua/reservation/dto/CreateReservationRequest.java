package com.jinhua.reservation.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.time.LocalDateTime;

/**
 * requestId 由客户端生成（例如 UUID），同一个 requestId 重复提交只会有一次生效。
 */
public record CreateReservationRequest(
        @NotNull(message = "不能为空") Long resourceId,
        @NotNull(message = "不能为空") LocalDateTime startAt,
        @NotNull(message = "不能为空") LocalDateTime endAt,
        @NotBlank(message = "不能为空") @Size(max = 64, message = "最长 64 位") String requestId) {
}

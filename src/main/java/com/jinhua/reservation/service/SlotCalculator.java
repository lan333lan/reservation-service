package com.jinhua.reservation.service;

import com.jinhua.reservation.common.ApiException;
import com.jinhua.reservation.domain.BookingResource;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.List;

/**
 * 把「一段预约时间」切成「若干个时间槽」。
 * 这是整个防超卖设计的地基：区间问题被拆成了离散的主键问题。
 */
@Component
public class SlotCalculator {

    private static final int MAX_MINUTES_PER_BOOKING = 4 * 60;

    public List<LocalDateTime> split(BookingResource resource, LocalDateTime start, LocalDateTime end) {
        int step = resource.getSlotMinutes() == null ? 0 : resource.getSlotMinutes();
        if (step <= 0) {
            throw ApiException.badRequest("资源时段粒度配置错误");
        }
        if (!start.isBefore(end)) {
            throw ApiException.badRequest("开始时间必须早于结束时间");
        }
        if (!start.toLocalDate().equals(end.toLocalDate())) {
            throw ApiException.badRequest("暂不支持跨天预约");
        }
        if (start.getSecond() != 0 || start.getNano() != 0 || end.getSecond() != 0 || end.getNano() != 0) {
            throw ApiException.badRequest("时间需精确到分钟");
        }
        if (start.getMinute() % step != 0) {
            throw ApiException.badRequest("开始时间必须按 " + step + " 分钟对齐");
        }

        long minutes = Duration.between(start, end).toMinutes();
        if (minutes % step != 0) {
            throw ApiException.badRequest("预约时长必须是 " + step + " 分钟的整数倍");
        }
        if (minutes > MAX_MINUTES_PER_BOOKING) {
            throw ApiException.badRequest("单次预约不能超过 4 小时");
        }

        LocalTime open = resource.getOpenTime();
        LocalTime close = resource.getCloseTime();
        if (start.toLocalTime().isBefore(open) || end.toLocalTime().isAfter(close)) {
            throw ApiException.badRequest("预约时间需在开放时间 " + open + " - " + close + " 之间");
        }
        if (start.isBefore(LocalDateTime.now())) {
            throw ApiException.badRequest("不能预约过去的时间");
        }

        List<LocalDateTime> slots = new ArrayList<>();
        for (LocalDateTime cursor = start; cursor.isBefore(end); cursor = cursor.plusMinutes(step)) {
            slots.add(cursor);
        }
        return slots;
    }

    /**
     * 某一天从开门到关门的完整时间网格，用于展示「哪些时段空着」。
     */
    public List<LocalDateTime> grid(BookingResource resource, LocalDate date) {
        List<LocalDateTime> slots = new ArrayList<>();
        LocalDateTime cursor = date.atTime(resource.getOpenTime());
        LocalDateTime end = date.atTime(resource.getCloseTime());
        int step = resource.getSlotMinutes();
        while (cursor.isBefore(end)) {
            slots.add(cursor);
            cursor = cursor.plusMinutes(step);
        }
        return slots;
    }
}

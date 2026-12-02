package com.jinhua.reservation.domain;

import java.util.EnumSet;
import java.util.Map;
import java.util.Set;

/**
 * 预约状态机。任何状态变更都必须先问 canGoTo，不能直接 UPDATE。
 *
 * PENDING --确认--> CONFIRMED --签到--> CHECKED_IN --结束--> COMPLETED
 *    |                  |
 *    +--超时/取消--> CANCELLED --恢复--> PENDING
 *                       +--未签到--> NO_SHOW
 */
public enum ReservationStatus {

    PENDING,
    CONFIRMED,
    CHECKED_IN,
    COMPLETED,
    CANCELLED,
    NO_SHOW;

    private static final Map<ReservationStatus, Set<ReservationStatus>> ALLOWED = Map.of(
            PENDING, EnumSet.of(CONFIRMED, CANCELLED),
            CONFIRMED, EnumSet.of(CHECKED_IN, CANCELLED, NO_SHOW),
            CHECKED_IN, EnumSet.of(COMPLETED),
            COMPLETED, EnumSet.noneOf(ReservationStatus.class),
            // 取消后可以“恢复”，回到待确认；恢复时要重新抢占时段，抢不到就失败
            CANCELLED, EnumSet.of(PENDING),
            NO_SHOW, EnumSet.noneOf(ReservationStatus.class)
    );

    public boolean canGoTo(ReservationStatus next) {
        return ALLOWED.getOrDefault(this, Set.of()).contains(next);
    }
}

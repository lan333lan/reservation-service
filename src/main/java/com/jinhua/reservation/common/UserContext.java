package com.jinhua.reservation.common;

/**
 * 当前登录用户。用 ThreadLocal 在 Controller/Service 之间传递，请求结束必须清掉。
 */
public final class UserContext {

    private static final ThreadLocal<Long> HOLDER = new ThreadLocal<>();

    private UserContext() {
    }

    public static void set(Long userId) {
        HOLDER.set(userId);
    }

    public static Long get() {
        return HOLDER.get();
    }

    public static long require() {
        Long userId = HOLDER.get();
        if (userId == null) {
            throw ApiException.unauthorized("未登录");
        }
        return userId;
    }

    public static void clear() {
        HOLDER.remove();
    }
}

package com.jinhua.reservation.common;

import org.slf4j.MDC;

/**
 * traceId 存在 MDC 里：一个请求一条日志链，排查问题时能串起来。
 */
public final class TraceId {

    public static final String KEY = "traceId";
    public static final String HEADER = "X-Trace-Id";

    private TraceId() {
    }

    public static String current() {
        String value = MDC.get(KEY);
        return value == null ? "-" : value;
    }
}

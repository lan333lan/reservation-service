package com.jinhua.reservation.config;

import com.jinhua.reservation.common.ApiException;
import com.jinhua.reservation.common.UserContext;
import com.jinhua.reservation.domain.UserSession;
import com.jinhua.reservation.mapper.SessionMapper;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.stereotype.Component;
import org.springframework.web.method.HandlerMethod;
import org.springframework.web.servlet.HandlerInterceptor;

import java.time.LocalDateTime;

@Component
public class AuthInterceptor implements HandlerInterceptor {

    private static final String PREFIX = "Bearer ";

    private final SessionMapper sessionMapper;

    public AuthInterceptor(SessionMapper sessionMapper) {
        this.sessionMapper = sessionMapper;
    }

    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) {
        if (!(handler instanceof HandlerMethod)) {
            return true;
        }
        String header = request.getHeader("Authorization");
        if (header == null || !header.startsWith(PREFIX)) {
            throw ApiException.unauthorized("未登录：请在请求头带上 Authorization: Bearer <token>");
        }
        String token = header.substring(PREFIX.length()).trim();
        UserSession session = sessionMapper.findValid(token, LocalDateTime.now());
        if (session == null) {
            throw ApiException.unauthorized("登录已过期，请重新登录");
        }
        UserContext.set(session.getUserId());
        return true;
    }

    @Override
    public void afterCompletion(HttpServletRequest request, HttpServletResponse response,
                                Object handler, Exception ex) {
        // 线程池复用线程，必须清理，否则会串用户
        UserContext.clear();
    }
}

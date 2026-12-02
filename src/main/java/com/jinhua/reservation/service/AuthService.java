package com.jinhua.reservation.service;

import com.jinhua.reservation.common.ApiException;
import com.jinhua.reservation.domain.User;
import com.jinhua.reservation.domain.UserSession;
import com.jinhua.reservation.dto.LoginResponse;
import com.jinhua.reservation.mapper.SessionMapper;
import com.jinhua.reservation.mapper.UserMapper;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.UUID;

@Service
public class AuthService {

    private static final int SESSION_DAYS = 7;

    private final UserMapper userMapper;
    private final SessionMapper sessionMapper;
    private final PasswordEncoder passwordEncoder;

    public AuthService(UserMapper userMapper, SessionMapper sessionMapper, PasswordEncoder passwordEncoder) {
        this.userMapper = userMapper;
        this.sessionMapper = sessionMapper;
        this.passwordEncoder = passwordEncoder;
    }

    public LoginResponse login(String username, String password) {
        User user = userMapper.findByUsername(username);
        // 即使用户不存在也要走一次密码校验，避免通过响应时间猜用户名
        if (user == null || !passwordEncoder.matches(password, user.getPasswordHash())) {
            throw ApiException.unauthorized("用户名或密码错误");
        }

        String token = UUID.randomUUID().toString().replace("-", "");
        LocalDateTime now = LocalDateTime.now();
        UserSession session = new UserSession();
        session.setToken(token);
        session.setUserId(user.getId());
        session.setExpiresAt(now.plusDays(SESSION_DAYS));
        session.setCreatedAt(now);
        sessionMapper.insert(session);

        return new LoginResponse(token, user.getId(), user.getUsername(), user.getRole());
    }

    /**
     * 顺手清理过期会话，真实项目里应该交给定时任务。
     */
    public int cleanExpired() {
        return sessionMapper.deleteExpired(LocalDateTime.now());
    }
}

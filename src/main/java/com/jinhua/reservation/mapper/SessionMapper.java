package com.jinhua.reservation.mapper;

import com.jinhua.reservation.domain.UserSession;
import org.apache.ibatis.annotations.Delete;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.time.LocalDateTime;

@Mapper
public interface SessionMapper {

    @Insert("INSERT INTO user_session(token, user_id, expires_at, created_at) "
            + "VALUES(#{token}, #{userId}, #{expiresAt}, #{createdAt})")
    int insert(UserSession session);

    @Select("SELECT token, user_id, expires_at, created_at FROM user_session "
            + "WHERE token = #{token} AND expires_at > #{now}")
    UserSession findValid(@Param("token") String token, @Param("now") LocalDateTime now);

    @Delete("DELETE FROM user_session WHERE expires_at <= #{now}")
    int deleteExpired(@Param("now") LocalDateTime now);
}

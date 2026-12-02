package com.jinhua.reservation.mapper;

import com.jinhua.reservation.domain.User;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Options;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;

@Mapper
public interface UserMapper {

    @Select("SELECT id, username, password_hash, role, credit_score FROM app_user WHERE username = #{username}")
    User findByUsername(String username);

    @Select("SELECT id, username, password_hash, role, credit_score FROM app_user WHERE id = #{id}")
    User findById(Long id);

    @Insert("INSERT INTO app_user(username, password_hash, role, credit_score, created_at) "
            + "VALUES(#{username}, #{passwordHash}, #{role}, #{creditScore}, NOW())")
    @Options(useGeneratedKeys = true, keyProperty = "id")
    int insert(User user);

    @Select("SELECT COUNT(*) FROM app_user")
    long count();

    @Update("UPDATE app_user SET credit_score = credit_score + #{delta} WHERE id = #{id}")
    int addCredit(@Param("id") Long id, @Param("delta") int delta);
}

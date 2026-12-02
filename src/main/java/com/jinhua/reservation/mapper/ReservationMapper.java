package com.jinhua.reservation.mapper;

import com.jinhua.reservation.domain.Reservation;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Options;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;

import java.util.List;

@Mapper
public interface ReservationMapper {

    String COLUMNS = "r.id, r.user_id, r.resource_id, r.start_at, r.end_at, r.status, "
            + "r.request_id, r.credit_delta, r.created_at, r.updated_at, b.name AS resource_name";

    @Insert("INSERT INTO reservation(user_id, resource_id, start_at, end_at, status, request_id, "
            + "credit_delta, created_at, updated_at) VALUES(#{userId}, #{resourceId}, #{startAt}, #{endAt}, "
            + "#{status}, #{requestId}, #{creditDelta}, #{createdAt}, #{updatedAt})")
    @Options(useGeneratedKeys = true, keyProperty = "id")
    int insert(Reservation reservation);

    @Select("SELECT " + COLUMNS + " FROM reservation r JOIN booking_resource b ON b.id = r.resource_id "
            + "WHERE r.id = #{id}")
    Reservation findById(Long id);

    @Select("SELECT " + COLUMNS + " FROM reservation r JOIN booking_resource b ON b.id = r.resource_id "
            + "WHERE r.user_id = #{userId} AND r.request_id = #{requestId}")
    Reservation findByUserAndRequestId(@Param("userId") Long userId, @Param("requestId") String requestId);

    @Select("SELECT " + COLUMNS + " FROM reservation r JOIN booking_resource b ON b.id = r.resource_id "
            + "WHERE r.user_id = #{userId} ORDER BY r.start_at DESC LIMIT 100")
    List<Reservation> findByUser(Long userId);

    /**
     * 带旧状态条件更新：并发下只有一个线程能把 PENDING 改成 CONFIRMED，返回 0 表示抢输了。
     */
    @Update("UPDATE reservation SET status = #{to}, updated_at = NOW() WHERE id = #{id} AND status = #{from}")
    int updateStatus(@Param("id") Long id, @Param("from") String from, @Param("to") String to);
}

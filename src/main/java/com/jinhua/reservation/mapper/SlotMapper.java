package com.jinhua.reservation.mapper;

import com.jinhua.reservation.domain.ResourceSlot;
import org.apache.ibatis.annotations.Delete;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.time.LocalDateTime;
import java.util.List;

@Mapper
public interface SlotMapper {

    @Insert("INSERT INTO resource_slot(resource_id, slot_start, slot_end, reservation_id) "
            + "VALUES(#{resourceId}, #{slotStart}, #{slotEnd}, #{reservationId})")
    int insert(ResourceSlot slot);

    @Select("SELECT id, resource_id, slot_start, slot_end, reservation_id FROM resource_slot "
            + "WHERE resource_id = #{resourceId} AND slot_start >= #{from} AND slot_start < #{to}")
    List<ResourceSlot> findByResourceAndRange(@Param("resourceId") Long resourceId,
                                              @Param("from") LocalDateTime from,
                                              @Param("to") LocalDateTime to);

    @Delete("DELETE FROM resource_slot WHERE reservation_id = #{reservationId}")
    int deleteByReservationId(Long reservationId);
}

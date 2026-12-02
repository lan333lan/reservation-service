package com.jinhua.reservation.mapper;

import com.jinhua.reservation.domain.BookingResource;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Options;
import org.apache.ibatis.annotations.Select;

import java.util.List;

@Mapper
public interface ResourceMapper {

    @Select("SELECT id, name, type, location, slot_minutes, open_time, close_time, status "
            + "FROM booking_resource WHERE status = 1 ORDER BY id")
    List<BookingResource> findAllActive();

    @Select("SELECT id, name, type, location, slot_minutes, open_time, close_time, status "
            + "FROM booking_resource WHERE id = #{id}")
    BookingResource findById(Long id);

    @Select("SELECT COUNT(*) FROM booking_resource")
    long count();

    @Insert("INSERT INTO booking_resource(name, type, location, slot_minutes, open_time, close_time, status) "
            + "VALUES(#{name}, #{type}, #{location}, #{slotMinutes}, #{openTime}, #{closeTime}, #{status})")
    @Options(useGeneratedKeys = true, keyProperty = "id")
    int insert(BookingResource resource);
}

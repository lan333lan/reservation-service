package com.jinhua.reservation.service;

import com.jinhua.reservation.common.ApiException;
import com.jinhua.reservation.domain.BookingResource;
import org.junit.jupiter.api.Test;

import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class SlotCalculatorTest {

    private final SlotCalculator calculator = new SlotCalculator();

    private BookingResource resource() {
        BookingResource resource = new BookingResource();
        resource.setSlotMinutes(30);
        resource.setOpenTime(LocalTime.of(8, 0));
        resource.setCloseTime(LocalTime.of(22, 0));
        resource.setStatus(1);
        return resource;
    }

    @Test
    void splitsTwoHoursIntoFourSlots() {
        LocalDateTime start = LocalDateTime.now().toLocalDate().plusDays(1).atTime(9, 0);

        List<LocalDateTime> slots = calculator.split(resource(), start, start.plusHours(2));

        assertEquals(4, slots.size());
        assertEquals(start, slots.get(0));
        assertEquals(start.plusMinutes(90), slots.get(3));
    }

    @Test
    void rejectsStartNotAlignedToSlot() {
        LocalDateTime start = LocalDateTime.now().toLocalDate().plusDays(1).atTime(9, 15);

        ApiException ex = assertThrows(ApiException.class,
                () -> calculator.split(resource(), start, start.plusHours(1)));

        assertEquals(400, ex.getCode());
    }

    @Test
    void rejectsOutsideOpenHours() {
        LocalDateTime start = LocalDateTime.now().toLocalDate().plusDays(1).atTime(7, 0);

        ApiException ex = assertThrows(ApiException.class,
                () -> calculator.split(resource(), start, start.plusHours(1)));

        assertEquals(400, ex.getCode());
    }

    @Test
    void rejectsCrossDayBooking() {
        LocalDateTime start = LocalDateTime.now().toLocalDate().plusDays(1).atTime(21, 30);

        ApiException ex = assertThrows(ApiException.class,
                () -> calculator.split(resource(), start, start.plusHours(2)));

        assertEquals(400, ex.getCode());
    }

    @Test
    void gridCoversWholeBusinessDay() {
        List<LocalDateTime> grid = calculator.grid(resource(), LocalDateTime.now().toLocalDate().plusDays(1));

        assertEquals(28, grid.size());
        assertEquals(LocalTime.of(8, 0), grid.get(0).toLocalTime());
    }
}

package com.jinhua.reservation.service;

import com.jinhua.reservation.common.ApiException;
import com.jinhua.reservation.domain.Reservation;
import com.jinhua.reservation.dto.CreateReservationRequest;
import com.jinhua.reservation.dto.ReservationView;
import com.jinhua.reservation.mapper.ReservationMapper;
import com.jinhua.reservation.mapper.ResourceMapper;
import com.jinhua.reservation.mapper.SlotMapper;
import com.jinhua.reservation.mapper.UserMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;

import java.time.LocalDate;
import java.time.LocalDateTime;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;

@SpringBootTest
@ActiveProfiles("test")
class ReservationServiceTest {

    @Autowired
    private ReservationService reservationService;
    @Autowired
    private UserMapper userMapper;
    @Autowired
    private ResourceMapper resourceMapper;
    @Autowired
    private SlotMapper slotMapper;
    @Autowired
    private ReservationMapper reservationMapper;

    private long userId;
    private long resourceId;

    @BeforeEach
    void setUp() {
        userId = userMapper.findByUsername("alice").getId();
        resourceId = resourceMapper.findAllActive().get(0).getId();
    }

    @Test
    void createsReservationInPendingStatus() {
        LocalDateTime start = LocalDate.now().plusDays(1).atTime(10, 0);

        ReservationView view = reservationService.create(userId, request(start, start.plusHours(1), "t-create"));

        assertNotNull(view.id());
        assertEquals("PENDING", view.status());
        assertEquals(2, slotsOf(start.toLocalDate()).size());
    }

    @Test
    void sameRequestIdReturnsSameReservation() {
        LocalDateTime start = LocalDate.now().plusDays(2).atTime(10, 0);

        ReservationView first = reservationService.create(userId, request(start, start.plusHours(1), "t-idem"));
        ReservationView second = reservationService.create(userId, request(start, start.plusHours(1), "t-idem"));

        assertEquals(first.id(), second.id());
        assertEquals(2, slotsOf(start.toLocalDate()).size());
    }

    @Test
    void overlappingSlotIsRejected() {
        LocalDateTime start = LocalDate.now().plusDays(3).atTime(10, 0);
        reservationService.create(userId, request(start, start.plusHours(1), "t-overlap-1"));

        LocalDateTime otherStart = start.plusMinutes(30);
        ApiException ex = assertThrows(ApiException.class, () -> reservationService.create(userId,
                request(otherStart, otherStart.plusHours(1), "t-overlap-2")));

        assertEquals(409, ex.getCode());
    }

    @Test
    void cancelReleasesTheSlot() {
        LocalDateTime start = LocalDate.now().plusDays(4).atTime(10, 0);
        ReservationView created = reservationService.create(userId, request(start, start.plusHours(1), "t-cancel-1"));

        ReservationView cancelled = reservationService.cancel(userId, created.id());

        assertEquals("CANCELLED", cancelled.status());
        assertEquals(0, slotsOf(start.toLocalDate()).size());

        ReservationView again = reservationService.create(userId, request(start, start.plusHours(1), "t-cancel-2"));
        assertEquals("PENDING", again.status());
    }

    @Test
    void checkInOutsideWindowIsRejected() {
        LocalDateTime start = LocalDate.now().plusDays(6).atTime(10, 0);
        ReservationView created = reservationService.create(userId, request(start, start.plusHours(1), "t-checkin"));
        reservationService.confirm(userId, created.id());

        ApiException ex = assertThrows(ApiException.class,
                () -> reservationService.checkIn(userId, created.id()));

        assertEquals(409, ex.getCode());
    }

    @Test
    void restoreBringsBackTheSlot() {
        LocalDateTime start = LocalDate.now().plusDays(7).atTime(10, 0);
        ReservationView created = reservationService.create(userId, request(start, start.plusHours(1), "t-restore-1"));
        reservationService.cancel(userId, created.id());
        assertEquals(0, slotsOf(start.toLocalDate()).size());

        ReservationView restored = reservationService.restore(userId, created.id());

        assertEquals("PENDING", restored.status());
        assertEquals(2, slotsOf(start.toLocalDate()).size());
    }

    @Test
    void restoreFailsWhenSomeoneElseTookTheSlot() {
        LocalDateTime start = LocalDate.now().plusDays(8).atTime(10, 0);
        ReservationView mine = reservationService.create(userId, request(start, start.plusHours(1), "t-restore-2"));
        reservationService.cancel(userId, mine.id());

        long bobId = userMapper.findByUsername("bob").getId();
        reservationService.create(bobId, request(start, start.plusHours(1), "t-restore-3"));

        ApiException ex = assertThrows(ApiException.class,
                () -> reservationService.restore(userId, mine.id()));

        assertEquals(409, ex.getCode());
    }

    private CreateReservationRequest request(LocalDateTime start, LocalDateTime end, String requestId) {
        return new CreateReservationRequest(resourceId, start, end, requestId);
    }

    private java.util.List<com.jinhua.reservation.domain.ResourceSlot> slotsOf(LocalDate date) {
        return slotMapper.findByResourceAndRange(resourceId, date.atStartOfDay(), date.plusDays(1).atStartOfDay());
    }
}

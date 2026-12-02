package com.jinhua.reservation.service;

import com.jinhua.reservation.common.ApiException;
import com.jinhua.reservation.domain.BookingResource;
import com.jinhua.reservation.domain.Reservation;
import com.jinhua.reservation.domain.ReservationStatus;
import com.jinhua.reservation.domain.ResourceSlot;
import com.jinhua.reservation.dto.CreateReservationRequest;
import com.jinhua.reservation.dto.ReservationView;
import com.jinhua.reservation.mapper.ReservationMapper;
import com.jinhua.reservation.mapper.ResourceMapper;
import com.jinhua.reservation.mapper.SlotMapper;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;

@Service
public class ReservationService {

    private final ReservationMapper reservationMapper;
    private final ResourceMapper resourceMapper;
    private final SlotMapper slotMapper;
    private final SlotCalculator slotCalculator;

    public ReservationService(ReservationMapper reservationMapper,
                              ResourceMapper resourceMapper,
                              SlotMapper slotMapper,
                              SlotCalculator slotCalculator) {
        this.reservationMapper = reservationMapper;
        this.resourceMapper = resourceMapper;
        this.slotMapper = slotMapper;
        this.slotCalculator = slotCalculator;
    }

    /**
     * 下单。并发正确性全靠 resource_slot 的唯一索引：
     * 两个请求同时抢占同一时段时，后插入的那条 SQL 会抛 DuplicateKeyException，
     * 整个事务回滚，对外表现为 409。
     */
    @Transactional
    public ReservationView create(long userId, CreateReservationRequest request) {
        Reservation existing = reservationMapper.findByUserAndRequestId(userId, request.requestId());
        if (existing != null) {
            return toView(existing);
        }

        BookingResource resource = resourceMapper.findById(request.resourceId());
        if (resource == null) {
            throw ApiException.notFound("资源不存在");
        }
        if (resource.getStatus() == null || resource.getStatus() != 1) {
            throw ApiException.conflict("资源已停用");
        }

        // 先把时间区间校验并切成槽位，非法请求在这里就会被拦掉
        List<LocalDateTime> slots = slotCalculator.split(resource, request.startAt(), request.endAt());

        Reservation reservation = new Reservation();
        reservation.setUserId(userId);
        reservation.setResourceId(resource.getId());
        reservation.setStartAt(request.startAt());
        reservation.setEndAt(request.endAt());
        reservation.setStatus(ReservationStatus.PENDING.name());
        reservation.setRequestId(request.requestId());
        reservation.setCreditDelta(0);
        LocalDateTime now = LocalDateTime.now();
        reservation.setCreatedAt(now);
        reservation.setUpdatedAt(now);
        reservationMapper.insert(reservation);

        try {
            for (LocalDateTime slotStart : slots) {
                ResourceSlot slot = new ResourceSlot();
                slot.setResourceId(resource.getId());
                slot.setSlotStart(slotStart);
                slot.setSlotEnd(slotStart.plusMinutes(resource.getSlotMinutes()));
                slot.setReservationId(reservation.getId());
                slotMapper.insert(slot);
            }
        } catch (DataIntegrityViolationException e) {
            // 唯一索引冲突：同一时段已经被别人抢走
            throw ApiException.conflict("该时段已被预约，请换一个时间");
        }

        return toView(reservationMapper.findById(reservation.getId()));
    }

    @Transactional
    public ReservationView confirm(long userId, long reservationId) {
        Reservation reservation = requireOwned(userId, reservationId);
        ReservationStatus current = statusOf(reservation);
        if (current == ReservationStatus.CONFIRMED) {
            return toView(reservation);
        }
        if (!current.canGoTo(ReservationStatus.CONFIRMED)) {
            throw ApiException.conflict("当前状态（" + current + "）不能确认");
        }
        int updated = reservationMapper.updateStatus(reservationId, current.name(),
                ReservationStatus.CONFIRMED.name());
        if (updated == 0) {
            throw ApiException.conflict("预约状态已变化，请刷新后重试");
        }
        return toView(reservationMapper.findById(reservationId));
    }

    @Transactional
    public ReservationView cancel(long userId, long reservationId) {
        Reservation reservation = requireOwned(userId, reservationId);
        ReservationStatus current = statusOf(reservation);
        if (current == ReservationStatus.CANCELLED) {
            return toView(reservation);
        }
        if (!current.canGoTo(ReservationStatus.CANCELLED)) {
            throw ApiException.conflict("当前状态（" + current + "）不能取消");
        }
        int updated = reservationMapper.updateStatus(reservationId, current.name(),
                ReservationStatus.CANCELLED.name());
        if (updated == 0) {
            throw ApiException.conflict("预约状态已变化，请刷新后重试");
        }
        // 释放时段：删掉槽位行，别人才能再约
        slotMapper.deleteByReservationId(reservationId);
        return toView(reservationMapper.findById(reservationId));
    }

    /**
     * 取消后反悔：把预约恢复成「待确认」。
     * 关键点：恢复时要重新抢占时段，如果已经被别人订走，就恢复失败（409）。
     */
    @Transactional
    public ReservationView restore(long userId, long reservationId) {
        Reservation reservation = requireOwned(userId, reservationId);
        ReservationStatus current = statusOf(reservation);
        if (current == ReservationStatus.PENDING) {
            return toView(reservation);
        }
        if (!current.canGoTo(ReservationStatus.PENDING)) {
            throw ApiException.conflict("只有「已取消」的预约可以恢复，当前状态：" + current);
        }
        if (reservation.getStartAt().isBefore(LocalDateTime.now())) {
            throw ApiException.conflict("预约时间已过，无法恢复");
        }

        BookingResource resource = resourceMapper.findById(reservation.getResourceId());
        if (resource == null) {
            throw ApiException.notFound("资源不存在");
        }
        List<LocalDateTime> slots = slotCalculator.split(resource,
                reservation.getStartAt(), reservation.getEndAt());

        try {
            for (LocalDateTime slotStart : slots) {
                ResourceSlot slot = new ResourceSlot();
                slot.setResourceId(resource.getId());
                slot.setSlotStart(slotStart);
                slot.setSlotEnd(slotStart.plusMinutes(resource.getSlotMinutes()));
                slot.setReservationId(reservationId);
                slotMapper.insert(slot);
            }
        } catch (DataIntegrityViolationException e) {
            // 恢复时被别人抢先占了，整个事务回滚
            throw ApiException.conflict("该时段已被他人预约，无法恢复");
        }

        int updated = reservationMapper.updateStatus(reservationId,
                ReservationStatus.CANCELLED.name(), ReservationStatus.PENDING.name());
        if (updated == 0) {
            throw ApiException.conflict("预约状态已变化，请刷新后重试");
        }
        return toView(reservationMapper.findById(reservationId));
    }

    @Transactional
    public ReservationView checkIn(long userId, long reservationId) {
        Reservation reservation = requireOwned(userId, reservationId);
        ReservationStatus current = statusOf(reservation);
        if (current == ReservationStatus.CHECKED_IN) {
            return toView(reservation);
        }
        if (!current.canGoTo(ReservationStatus.CHECKED_IN)) {
            throw ApiException.conflict("当前状态（" + current + "）不能签到");
        }
        LocalDateTime now = LocalDateTime.now();
        if (now.isBefore(reservation.getStartAt().minusMinutes(15))
                || now.isAfter(reservation.getStartAt().plusMinutes(30))) {
            throw ApiException.conflict("不在签到时间窗口内（开始前 15 分钟 ~ 开始后 30 分钟）");
        }
        int updated = reservationMapper.updateStatus(reservationId, current.name(),
                ReservationStatus.CHECKED_IN.name());
        if (updated == 0) {
            throw ApiException.conflict("预约状态已变化，请刷新后重试");
        }
        return toView(reservationMapper.findById(reservationId));
    }

    public List<ReservationView> mine(long userId) {
        return reservationMapper.findByUser(userId).stream().map(this::toView).toList();
    }

    private Reservation requireOwned(long userId, long reservationId) {
        Reservation reservation = reservationMapper.findById(reservationId);
        if (reservation == null || reservation.getUserId() != userId) {
            // 不区分「不存在」和「不属于你」，避免泄露他人预约 id
            throw ApiException.notFound("预约不存在");
        }
        return reservation;
    }

    private ReservationStatus statusOf(Reservation reservation) {
        try {
            return ReservationStatus.valueOf(reservation.getStatus());
        } catch (IllegalArgumentException e) {
            throw ApiException.conflict("未知的预约状态：" + reservation.getStatus());
        }
    }

    private ReservationView toView(Reservation reservation) {
        return new ReservationView(reservation.getId(), reservation.getResourceId(), reservation.getResourceName(),
                reservation.getStartAt(), reservation.getEndAt(), reservation.getStatus(),
                reservation.getCreatedAt());
    }
}

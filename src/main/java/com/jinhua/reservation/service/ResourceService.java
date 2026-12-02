package com.jinhua.reservation.service;

import com.jinhua.reservation.common.ApiException;
import com.jinhua.reservation.domain.BookingResource;
import com.jinhua.reservation.domain.ResourceSlot;
import com.jinhua.reservation.dto.ResourceView;
import com.jinhua.reservation.dto.SlotView;
import com.jinhua.reservation.mapper.ResourceMapper;
import com.jinhua.reservation.mapper.SlotMapper;
import org.springframework.stereotype.Service;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

@Service
public class ResourceService {

    private final ResourceMapper resourceMapper;
    private final SlotMapper slotMapper;
    private final SlotCalculator slotCalculator;

    public ResourceService(ResourceMapper resourceMapper, SlotMapper slotMapper, SlotCalculator slotCalculator) {
        this.resourceMapper = resourceMapper;
        this.slotMapper = slotMapper;
        this.slotCalculator = slotCalculator;
    }

    public List<ResourceView> list() {
        return resourceMapper.findAllActive().stream()
                .map(r -> new ResourceView(r.getId(), r.getName(), r.getType(), r.getLocation(),
                        r.getSlotMinutes(), r.getOpenTime(), r.getCloseTime()))
                .toList();
    }

    public List<SlotView> slots(long resourceId, LocalDate date) {
        BookingResource resource = resourceMapper.findById(resourceId);
        if (resource == null) {
            throw ApiException.notFound("资源不存在");
        }
        if (resource.getStatus() == null || resource.getStatus() != 1) {
            throw ApiException.conflict("资源已停用");
        }

        LocalDate today = LocalDate.now();
        if (date.isBefore(today)) {
            throw ApiException.badRequest("不能查询过去的日期");
        }
        if (date.isAfter(today.plusDays(14))) {
            throw ApiException.badRequest("最多查询未来 14 天");
        }

        // 一次查出当天所有已占用槽位，避免在循环里查数据库（N+1）
        Set<LocalDateTime> taken = slotMapper
                .findByResourceAndRange(resourceId, date.atStartOfDay(), date.plusDays(1).atStartOfDay())
                .stream()
                .map(ResourceSlot::getSlotStart)
                .collect(Collectors.toSet());

        LocalDateTime now = LocalDateTime.now();
        return slotCalculator.grid(resource, date).stream()
                .filter(start -> start.isAfter(now))
                .map(start -> new SlotView(start, start.plusMinutes(resource.getSlotMinutes()),
                        !taken.contains(start)))
                .toList();
    }
}

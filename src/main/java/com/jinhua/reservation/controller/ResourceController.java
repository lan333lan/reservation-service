package com.jinhua.reservation.controller;

import com.jinhua.reservation.common.ApiResponse;
import com.jinhua.reservation.dto.ResourceView;
import com.jinhua.reservation.dto.SlotView;
import com.jinhua.reservation.service.ResourceService;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDate;
import java.util.List;

@RestController
@RequestMapping("/api/resources")
public class ResourceController {

    private final ResourceService resourceService;

    public ResourceController(ResourceService resourceService) {
        this.resourceService = resourceService;
    }

    @GetMapping
    public ApiResponse<List<ResourceView>> list() {
        return ApiResponse.ok(resourceService.list());
    }

    @GetMapping("/{id}/slots")
    public ApiResponse<List<SlotView>> slots(
            @PathVariable("id") long id,
            @RequestParam("date") @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date) {
        return ApiResponse.ok(resourceService.slots(id, date));
    }
}

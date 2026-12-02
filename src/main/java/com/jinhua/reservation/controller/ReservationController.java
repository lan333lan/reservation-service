package com.jinhua.reservation.controller;

import com.jinhua.reservation.common.ApiResponse;
import com.jinhua.reservation.common.UserContext;
import com.jinhua.reservation.dto.CreateReservationRequest;
import com.jinhua.reservation.dto.ReservationView;
import com.jinhua.reservation.service.ReservationService;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/reservations")
public class ReservationController {

    private final ReservationService reservationService;

    public ReservationController(ReservationService reservationService) {
        this.reservationService = reservationService;
    }

    @PostMapping
    public ApiResponse<ReservationView> create(@Valid @RequestBody CreateReservationRequest request) {
        return ApiResponse.ok(reservationService.create(UserContext.require(), request));
    }

    @GetMapping("/mine")
    public ApiResponse<List<ReservationView>> mine() {
        return ApiResponse.ok(reservationService.mine(UserContext.require()));
    }

    @PostMapping("/{id}/confirm")
    public ApiResponse<ReservationView> confirm(@PathVariable("id") long id) {
        return ApiResponse.ok(reservationService.confirm(UserContext.require(), id));
    }

    @PostMapping("/{id}/check-in")
    public ApiResponse<ReservationView> checkIn(@PathVariable("id") long id) {
        return ApiResponse.ok(reservationService.checkIn(UserContext.require(), id));
    }

    @PostMapping("/{id}/cancel")
    public ApiResponse<ReservationView> cancel(@PathVariable("id") long id) {
        return ApiResponse.ok(reservationService.cancel(UserContext.require(), id));
    }

    @PostMapping("/{id}/restore")
    public ApiResponse<ReservationView> restore(@PathVariable("id") long id) {
        return ApiResponse.ok(reservationService.restore(UserContext.require(), id));
    }
}

package com.jinhua.reservation.service;

import com.jinhua.reservation.common.ApiException;
import com.jinhua.reservation.dto.CreateReservationRequest;
import com.jinhua.reservation.mapper.ResourceMapper;
import com.jinhua.reservation.mapper.UserMapper;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * 这个用例是整个项目的「含金量」所在：
 * 8 个线程同时抢同一个时段，必须只有 1 个成功。
 */
@SpringBootTest
@ActiveProfiles("test")
class ReservationConcurrencyTest {

    private static final int THREADS = 8;

    @Autowired
    private ReservationService reservationService;
    @Autowired
    private UserMapper userMapper;
    @Autowired
    private ResourceMapper resourceMapper;

    @Test
    void onlyOneOfManyConcurrentRequestsWins() throws Exception {
        long userId = userMapper.findByUsername("bob").getId();
        long resourceId = resourceMapper.findAllActive().get(0).getId();
        LocalDateTime start = LocalDate.now().plusDays(5).atTime(10, 0);
        LocalDateTime end = start.plusHours(1);

        ExecutorService pool = Executors.newFixedThreadPool(THREADS);
        CountDownLatch ready = new CountDownLatch(THREADS);
        CountDownLatch go = new CountDownLatch(1);
        AtomicInteger success = new AtomicInteger();
        AtomicInteger conflict = new AtomicInteger();
        List<Future<?>> futures = new ArrayList<>();

        for (int i = 0; i < THREADS; i++) {
            final int index = i;
            futures.add(pool.submit(() -> {
                ready.countDown();
                go.await(10, TimeUnit.SECONDS);
                try {
                    reservationService.create(userId,
                            new CreateReservationRequest(resourceId, start, end, "race-" + index));
                    success.incrementAndGet();
                } catch (ApiException e) {
                    if (e.getCode() == 409) {
                        conflict.incrementAndGet();
                    } else {
                        throw e;
                    }
                }
                return null;
            }));
        }

        assertTrue(ready.await(10, TimeUnit.SECONDS), "线程没有全部就绪");
        go.countDown();
        for (Future<?> future : futures) {
            future.get(30, TimeUnit.SECONDS);
        }
        pool.shutdown();

        assertEquals(1, success.get(), "同一时段只能有一个预约成功");
        assertEquals(THREADS - 1, conflict.get(), "其余请求都应该是 409");
    }
}

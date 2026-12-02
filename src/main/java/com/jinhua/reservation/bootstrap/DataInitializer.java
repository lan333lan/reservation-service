package com.jinhua.reservation.bootstrap;

import com.jinhua.reservation.domain.BookingResource;
import com.jinhua.reservation.domain.User;
import com.jinhua.reservation.mapper.ResourceMapper;
import com.jinhua.reservation.mapper.UserMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;

import java.time.LocalTime;

/**
 * 首次启动灌入演示数据。生产环境应该用 Flyway 迁移，这里是为了让项目开箱即跑。
 */
@Component
public class DataInitializer implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(DataInitializer.class);

    private final UserMapper userMapper;
    private final ResourceMapper resourceMapper;
    private final PasswordEncoder passwordEncoder;

    public DataInitializer(UserMapper userMapper, ResourceMapper resourceMapper, PasswordEncoder passwordEncoder) {
        this.userMapper = userMapper;
        this.resourceMapper = resourceMapper;
        this.passwordEncoder = passwordEncoder;
    }

    @Override
    public void run(ApplicationArguments args) {
        initUsers();
        initResources();
    }

    private void initUsers() {
        if (userMapper.count() > 0) {
            return;
        }
        createUser("admin", "123456", "ADMIN");
        createUser("alice", "123456", "USER");
        createUser("bob", "123456", "USER");
        log.info("已初始化 3 个演示账号：admin / alice / bob，密码均为 123456");
    }

    private void createUser(String username, String rawPassword, String role) {
        User user = new User();
        user.setUsername(username);
        user.setPasswordHash(passwordEncoder.encode(rawPassword));
        user.setRole(role);
        user.setCreditScore(100);
        userMapper.insert(user);
    }

    private void initResources() {
        if (resourceMapper.count() > 0) {
            return;
        }
        createResource("3D 打印实验室", "LAB", "实验楼 A301", 30, LocalTime.of(8, 0), LocalTime.of(22, 0));
        createResource("会议室 201", "MEETING", "行政楼 2 层", 30, LocalTime.of(9, 0), LocalTime.of(18, 0));
        createResource("遥感影像工作站", "WORKSTATION", "实验楼 B105", 60, LocalTime.of(8, 0), LocalTime.of(20, 0));
        log.info("已初始化 3 个可预约资源");
    }

    private void createResource(String name, String type, String location,
                                int slotMinutes, LocalTime open, LocalTime close) {
        BookingResource resource = new BookingResource();
        resource.setName(name);
        resource.setType(type);
        resource.setLocation(location);
        resource.setSlotMinutes(slotMinutes);
        resource.setOpenTime(open);
        resource.setCloseTime(close);
        resource.setStatus(1);
        resourceMapper.insert(resource);
    }
}

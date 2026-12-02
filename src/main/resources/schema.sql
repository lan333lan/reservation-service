-- MySQL 8 建表脚本（可重复执行：全部 IF NOT EXISTS）
-- 关键设计：resource_slot 的 uk_slot_resource_start 是并发防重的唯一防线

CREATE TABLE IF NOT EXISTS app_user (
  id            BIGINT       NOT NULL AUTO_INCREMENT,
  username      VARCHAR(32)  NOT NULL,
  password_hash VARCHAR(100) NOT NULL,
  role          VARCHAR(16)  NOT NULL DEFAULT 'USER',
  credit_score  INT          NOT NULL DEFAULT 100,
  created_at    DATETIME     NOT NULL,
  PRIMARY KEY (id),
  UNIQUE KEY uk_user_username (username)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='用户';

CREATE TABLE IF NOT EXISTS booking_resource (
  id           BIGINT      NOT NULL AUTO_INCREMENT,
  name         VARCHAR(64) NOT NULL,
  type         VARCHAR(32) NOT NULL,
  location     VARCHAR(128) DEFAULT NULL,
  slot_minutes INT         NOT NULL DEFAULT 30,
  open_time    TIME        NOT NULL,
  close_time   TIME        NOT NULL,
  status       TINYINT     NOT NULL DEFAULT 1 COMMENT '1 可用 0 停用',
  PRIMARY KEY (id),
  KEY idx_resource_status (status)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='可预约资源';

-- 一行 = 一个被占用的时间槽；行存在即被占用。
-- (resource_id, slot_start) 唯一：并发插入时只有一个人能成功。
CREATE TABLE IF NOT EXISTS resource_slot (
  id             BIGINT   NOT NULL AUTO_INCREMENT,
  resource_id    BIGINT   NOT NULL,
  slot_start     DATETIME NOT NULL,
  slot_end       DATETIME NOT NULL,
  reservation_id BIGINT   NOT NULL,
  PRIMARY KEY (id),
  UNIQUE KEY uk_slot_resource_start (resource_id, slot_start),
  KEY idx_slot_reservation (reservation_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='时间槽占用';

CREATE TABLE IF NOT EXISTS reservation (
  id           BIGINT      NOT NULL AUTO_INCREMENT,
  user_id      BIGINT      NOT NULL,
  resource_id  BIGINT      NOT NULL,
  start_at     DATETIME    NOT NULL,
  end_at       DATETIME    NOT NULL,
  status       VARCHAR(16) NOT NULL COMMENT 'PENDING/CONFIRMED/CHECKED_IN/COMPLETED/CANCELLED/NO_SHOW',
  request_id   VARCHAR(64) NOT NULL COMMENT '客户端幂等键',
  credit_delta INT         NOT NULL DEFAULT 0,
  created_at   DATETIME    NOT NULL,
  updated_at   DATETIME    NOT NULL,
  PRIMARY KEY (id),
  UNIQUE KEY uk_reservation_request (user_id, request_id),
  KEY idx_reservation_user_time (user_id, start_at),
  KEY idx_reservation_status_time (status, start_at)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='预约单';

CREATE TABLE IF NOT EXISTS user_session (
  token      CHAR(32) NOT NULL,
  user_id    BIGINT   NOT NULL,
  expires_at DATETIME NOT NULL,
  created_at DATETIME NOT NULL,
  PRIMARY KEY (token),
  KEY idx_session_user (user_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='登录会话';

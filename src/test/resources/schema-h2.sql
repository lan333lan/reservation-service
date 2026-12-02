-- H2（MySQL 兼容模式）测试建表脚本
-- 与 schema.sql 保持同步；差异：不能写 ENGINE/CHARSET，索引用独立语句

CREATE TABLE IF NOT EXISTS app_user (
  id            BIGINT       NOT NULL AUTO_INCREMENT,
  username      VARCHAR(32)  NOT NULL,
  password_hash VARCHAR(100) NOT NULL,
  role          VARCHAR(16)  NOT NULL DEFAULT 'USER',
  credit_score  INT          NOT NULL DEFAULT 100,
  created_at    DATETIME     NOT NULL,
  PRIMARY KEY (id),
  CONSTRAINT uk_user_username UNIQUE (username)
);

CREATE TABLE IF NOT EXISTS booking_resource (
  id           BIGINT      NOT NULL AUTO_INCREMENT,
  name         VARCHAR(64) NOT NULL,
  type         VARCHAR(32) NOT NULL,
  location     VARCHAR(128) DEFAULT NULL,
  slot_minutes INT         NOT NULL DEFAULT 30,
  open_time    TIME        NOT NULL,
  close_time   TIME        NOT NULL,
  status       TINYINT     NOT NULL DEFAULT 1,
  PRIMARY KEY (id)
);

CREATE TABLE IF NOT EXISTS resource_slot (
  id             BIGINT   NOT NULL AUTO_INCREMENT,
  resource_id    BIGINT   NOT NULL,
  slot_start     DATETIME NOT NULL,
  slot_end       DATETIME NOT NULL,
  reservation_id BIGINT   NOT NULL,
  PRIMARY KEY (id),
  CONSTRAINT uk_slot_resource_start UNIQUE (resource_id, slot_start)
);

CREATE TABLE IF NOT EXISTS reservation (
  id           BIGINT      NOT NULL AUTO_INCREMENT,
  user_id      BIGINT      NOT NULL,
  resource_id  BIGINT      NOT NULL,
  start_at     DATETIME    NOT NULL,
  end_at       DATETIME    NOT NULL,
  status       VARCHAR(16) NOT NULL,
  request_id   VARCHAR(64) NOT NULL,
  credit_delta INT         NOT NULL DEFAULT 0,
  created_at   DATETIME    NOT NULL,
  updated_at   DATETIME    NOT NULL,
  PRIMARY KEY (id),
  CONSTRAINT uk_reservation_request UNIQUE (user_id, request_id)
);

CREATE TABLE IF NOT EXISTS user_session (
  token      CHAR(32) NOT NULL,
  user_id    BIGINT   NOT NULL,
  expires_at DATETIME NOT NULL,
  created_at DATETIME NOT NULL,
  PRIMARY KEY (token)
);

CREATE INDEX IF NOT EXISTS idx_resource_status ON booking_resource (status);
CREATE INDEX IF NOT EXISTS idx_slot_reservation ON resource_slot (reservation_id);
CREATE INDEX IF NOT EXISTS idx_reservation_user_time ON reservation (user_id, start_at);
CREATE INDEX IF NOT EXISTS idx_reservation_status_time ON reservation (status, start_at);
CREATE INDEX IF NOT EXISTS idx_session_user ON user_session (user_id);

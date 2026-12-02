# 资源预约与调度服务

> 把「谁在什么时间用什么资源」这件事做对：**不超卖、可取消、可追溯**。

一个后端练手项目。目标不是堆功能，而是把**并发正确性**这一件事讲透：
为什么「先查再插」一定会超卖，以及如何把「区间冲突」变成数据库的原子操作。

技术栈：`Java 21` · `Spring Boot 3.5` · `MyBatis` · `MySQL 8` · `H2`（测试） · `JUnit 5`

---

## 这个项目解决什么问题

实验室仪器、会议室这类资源，同一时刻只能被一个人占用。用 Excel 或群接龙时会出现：

- 两个人同时填了同一时段，谁都不知道冲突了
- 有人占了不用，别人也约不上
- 出了问题查不到是谁、什么时候改的

这个项目把预约做成一个有状态、可校验、可追溯的服务。

## 功能

| 模块 | 说明 |
|---|---|
| 登录鉴权 | BCrypt 校验密码，服务端会话 token，拦截器统一校验 |
| 资源与时段 | 按天返回 30 分钟粒度的时间网格，标记空闲/占用 |
| 下单 | 幂等（`requestId`），并发安全（唯一索引兜底） |
| 状态机 | `待确认 → 已确认 → 已签到 → 已完成`，非法流转直接拒绝 |
| 取消 / 恢复 | 取消释放时段；恢复时重新抢占，抢不到就失败 |
| 统一返回 | `{code, message, data, traceId}`，每请求一个 traceId |
| 演示页面 | 内置 `demo.html`，登录、下单、确认、取消全流程可点 |

## 核心设计：为什么「先查再插」一定会超卖

```java
// 错误示范
List<Slot> busy = slotMapper.selectBusy(resourceId, start, end); // 快照读，不加锁
if (busy.isEmpty()) {
    reservationMapper.insert(r);   // 两个事务都读到空，都插入，都成功
}
```

InnoDB 默认的 RR 隔离级别下，普通 `SELECT` 是 MVCC 快照读。两个并发事务看到同一份「空」，
插入互不阻塞。即使加 `FOR UPDATE`，没有匹配行时锁的是**间隙**，而间隙锁在唯一索引等值查询下
会退化成记录锁，照样拦不住。

**解法**：把时间轴按 30 分钟离散成槽位，用唯一索引裁决。

```sql
CREATE TABLE resource_slot (
  resource_id BIGINT   NOT NULL,
  slot_start  DATETIME NOT NULL,
  reservation_id BIGINT NOT NULL,
  UNIQUE KEY uk_slot_resource_start (resource_id, slot_start)   -- 并发正确性全靠它
);
```

- 下单：一个事务里插入 N 行槽位，任意一行冲突 → 整体回滚 → 返回 409
- 取消：删除该预约的槽位行，时段立即释放
- 查询：代码生成时间网格 − 已占用槽位，一次查询，无 N+1

| 方案 | 正确性 | 代价 |
|---|---|---|
| 应用层查重 | ❌ 有竞态 | 0 |
| `SELECT ... FOR UPDATE` | ⚠️ 依赖索引与隔离级别，易踩间隙锁 | 锁竞争高 |
| Redis 分布式锁 | ⚠️ 锁过期 / 主从切换会失效 | 引入外部依赖 |
| **槽位表 + 唯一索引** | ✅ 数据库原子保证 | 粒度固定、取消要删行 |
| PostgreSQL 排他约束 | ✅ 最优雅 | 要换数据库 |

完整取舍见 [`docs/adr/001-时间冲突用槽位唯一索引.md`](docs/adr/001-时间冲突用槽位唯一索引.md)。

## 接口

| 方法 | 路径 | 说明 |
|---|---|---|
| POST | `/api/auth/login` | 登录，返回 token |
| GET | `/api/resources` | 资源列表 |
| GET | `/api/resources/{id}/slots?date=YYYY-MM-DD` | 某天时段及是否空闲 |
| POST | `/api/reservations` | 下单（body 需带 `requestId`） |
| GET | `/api/reservations/mine` | 我的预约 |
| POST | `/api/reservations/{id}/confirm` | 确认 |
| POST | `/api/reservations/{id}/check-in` | 签到（开始前 15 分钟 ~ 开始后 30 分钟） |
| POST | `/api/reservations/{id}/cancel` | 取消并释放时段 |
| POST | `/api/reservations/{id}/restore` | 恢复已取消的预约（需重新抢占时段） |

统一返回：`{ "code": 0, "message": "ok", "data": ..., "traceId": "..." }`

错误码：`400` 参数/时间不合法 · `401` 未登录 · `404` 不存在或无权 · `409` 时段冲突/状态不允许。

## 快速开始

### 前置

- JDK 21
- Maven 3.8+
- MySQL 8

### 1. 建库

```sql
CREATE DATABASE reservation DEFAULT CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci;
CREATE USER 'app'@'%' IDENTIFIED BY 'app123456';
GRANT ALL PRIVILEGES ON reservation.* TO 'app'@'%';
```

### 2. 改配置

`src/main/resources/application.yml` 里改数据库地址和账号（默认 `127.0.0.1:3306`，`app/app123456`）。

表结构会在启动时由 `schema.sql` 自动创建，演示数据由 `DataInitializer` 首次启动写入。

### 3. 启动

```bash
mvn spring-boot:run
```

### 4. 打开演示页

```
http://localhost:8080/demo.html
```

演示账号：`admin` / `alice` / `bob`，密码都是 `123456`。

### 5. 跑测试

```bash
mvn test
```

## 实测

```
30 个 HTTP 请求同时抢同一时段
成功 200 : 1
冲突 409 : 29
其他错误 : 0
延迟     : p50 35ms / p95 46ms / p99 52ms

数据库最终只有 1 张预约单、2 个槽位行 —— 0 超卖
```

测试：13 个（5 个纯逻辑单测 + 7 个服务集成测试 + 1 个并发用例），全部通过。

## 目录结构

```
src/main/java/com/jinhua/reservation/
├─ common/       统一返回、异常、traceId、UserContext
├─ config/       拦截器、密码编码器
├─ controller/   参数与返回
├─ service/      业务、事务、槽位计算
├─ domain/       实体、状态机
├─ mapper/       MyBatis 注解 SQL
└─ bootstrap/    演示数据
src/main/resources/
├─ application.yml
├─ schema.sql            MySQL 建表
└─ static/demo.html      演示页面
docs/adr/                设计决策记录
```

## 设计取舍

- **认证用服务端会话而不是 JWT**：可立即撤销，实现简单；代价是每请求查一次库。
  迁移路径见 [`docs/adr/002-认证先用服务端会话.md`](docs/adr/002-认证先用服务端会话.md)。
- **没有引入 Redis**：单机几十 QPS，缓存属于过度设计；并发正确性也不该依赖缓存。
- **槽位粒度固定 30 分钟**：换取数据库层的原子约束，代价是不支持任意时长。

## TODO

- [ ] 15 分钟未确认自动取消（`@Scheduled` 或延迟队列）
- [ ] 候补队列：有人取消时自动通知下一位
- [ ] Docker Compose 一键启动
- [ ] Prometheus 指标 + k6 正式压测报告

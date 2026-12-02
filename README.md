# 资源预约与调度服务

> 把「谁在什么时间用什么资源」这件事做对：**不超卖、可取消、可追溯**。

后端练手项目，目标不是功能多，而是把**并发正确性**这一件事讲透：
为什么“先查再插”一定会超卖，以及如何用数据库唯一索引把区间冲突变成原子操作。

技术栈：`Java 21` · `Spring Boot 3.5` · `MyBatis` · `MySQL 8` · `H2`（测试） · `JUnit 5`

---

## 快速开始（Windows）

需要两个终端窗口。

```powershell
# 终端 1：启动 MySQL（项目自带，数据目录在 dev-env/mysql-data）
.\scripts\dev-db.cmd

# 终端 2：编译并启动应用
.\scripts\dev-build.cmd
.\scripts\dev-app.cmd
```

> 用 `.cmd` 而不是 `.ps1`：Windows 默认禁止运行 PowerShell 脚本。`.cmd` 只是包装，
> 内部用 `-ExecutionPolicy Bypass` 调用同名 `.ps1`。

默认地址 `http://127.0.0.1:8080`，演示账号 `admin / 123456`、`alice / 123456`、`bob / 123456`。

跑一遍端到端验证（另开一个终端）：

```powershell
.\scripts\smoke.cmd        # 登录 / 下单 / 幂等 / 冲突 / 取消 / 越权
.\scripts\race.cmd 30      # 30 个请求同时抢同一时段，断言只有 1 个成功
.\scripts\dev-test.cmd     # 11 个单元/集成测试（H2，不需要 MySQL）
```

---

## 已实现

| 模块 | 说明 |
|---|---|
| 登录 | BCrypt 校验 + 服务端会话 token（7 天），拦截器统一鉴权 |
| 资源 | 列表、按天查询空闲时段（返回时间网格 + 占用标记） |
| 预约 | 下单、确认、签到、取消；`requestId` 幂等 |
| 并发控制 | 时间槽表 + `UNIQUE(resource_id, slot_start)`，数据库层兜底 |
| 状态机 | `PENDING → CONFIRMED → CHECKED_IN → COMPLETED`，非法迁移返回 409 |
| 可观测 | 每请求 traceId（MDC + 响应头）、统一返回体、全局异常处理 |
| 测试 | 5 个纯逻辑单测 + 5 个服务集成测试 + 1 个并发用例（共 11 个） |

**尚未实现（下一步）**：JWT、候补队列、15 分钟自动关单、Redis 缓存与限流、Docker 部署、Prometheus 监控、k6 压测。

---

## 请求链路

```
客户端
  │  Authorization: Bearer <token>
  ▼
TraceIdFilter        生成 traceId，写入 MDC 与响应头
  ▼
AuthInterceptor      查 user_session，校验过期，写入 UserContext
  ▼
Controller           只做参数校验与返回包装
  ▼
Service              @Transactional，业务规则与状态机
  ▼
Mapper (MyBatis)     SQL 全部手写
  ▼
MySQL                resource_slot 的唯一索引是并发正确性的最后防线
```

---

## 数据模型

```
app_user 1 ──< user_session
    │
    │ 1
    ▼
reservation >── 1 booking_resource
    │
    │ 1
    ▼
resource_slot   ← 一行 = 一个被占用的 30 分钟槽
```

| 表 | 作用 | 关键约束 |
|---|---|---|
| `app_user` | 用户与信用分 | `UNIQUE(username)` |
| `user_session` | 登录会话 | 主键 token，`expires_at` |
| `booking_resource` | 可预约资源 | 开放时间、槽位粒度 |
| `reservation` | 预约单 | `UNIQUE(user_id, request_id)` 幂等 |
| `resource_slot` | 时间槽占用 | **`UNIQUE(resource_id, slot_start)`** |

---

## 核心设计：为什么“先查再插”一定会超卖

```java
// 错误示范
List<Slot> busy = slotMapper.selectBusy(resourceId, start, end); // 快照读，不加锁
if (busy.isEmpty()) {
    reservationMapper.insert(r);   // 两个事务都读到空，都插入，都成功
}
```

普通 `SELECT` 是 MVCC 快照读，两个并发事务看到同一份「空」，插入互不阻塞。
即使加 `FOR UPDATE`，没有匹配行时锁的是间隙；间隙锁在唯一索引等值查询下会退化成记录锁，照样拦不住。

**本项目的解法**：把「时间区间」切成「30 分钟槽位」，让数据库的唯一索引来裁决。

```sql
UNIQUE KEY uk_slot_resource_start (resource_id, slot_start)
```

- 下单：同一事务里插入 N 行槽位，任意一行冲突 → 整个事务回滚 → 返回 409
- 取消：删除该预约的槽位行，时段立即释放
- 查询：代码生成时间网格 − 已占用槽位 = 空闲时段，一次查询，无 N+1

| 方案 | 正确性 | 代价 |
|---|---|---|
| 应用层查重 | ❌ 有竞态 | 0 |
| `SELECT ... FOR UPDATE` | ⚠️ 依赖索引与隔离级别，易踩间隙锁 | 锁竞争高 |
| Redis 分布式锁 | ⚠️ 锁过期 / 主从切换会失效 | 引入外部依赖 |
| **槽位表 + 唯一索引** | ✅ 数据库原子保证 | 粒度固定、取消要删行 |
| PostgreSQL 排他约束 | ✅ 最优雅 | 要换数据库 |

**代价要主动说**：粒度固定 30 分钟，45 分钟预约需向上取整；不支持跨天；槽位表随预约量增长，需要按年归档。

详见 [`docs/adr/001-时间冲突用槽位唯一索引.md`](docs/adr/001-时间冲突用槽位唯一索引.md)。

---

## 接口

| 方法 | 路径 | 说明 |
|---|---|---|
| POST | `/api/auth/login` | 登录，返回 token |
| GET | `/api/resources` | 资源列表 |
| GET | `/api/resources/{id}/slots?date=YYYY-MM-DD` | 某天时段及是否空闲 |
| POST | `/api/reservations` | 下单（body 需带 `requestId`） |
| GET | `/api/reservations/mine` | 我的预约 |
| POST | `/api/reservations/{id}/confirm` | 确认 |
| POST | `/api/reservations/{id}/check-in` | 签到 |
| POST | `/api/reservations/{id}/cancel` | 取消并释放时段 |

统一返回：`{ "code": 0, "message": "ok", "data": ..., "traceId": "..." }`

常用错误码：`400` 参数/时间不合法 · `401` 未登录 · `404` 不存在或无权 · `409` 时段冲突/状态不允许。

---

## 实测结果（本机，非压测环境）

```
30 个 HTTP 请求同时抢同一时段
成功 200 : 1
冲突 409 : 29
其他错误 : 0
延迟     : p50 35ms / p95 46ms / p99 52ms
```

数据库最终只有 1 张预约单、2 个槽位行 —— **0 超卖**。

单元/集成测试：`mvn test` → 11 passed。

---

## 目录结构

```
reservation-service/
├─ src/main/java/com/jinhua/reservation/
│  ├─ common/       统一返回、异常、traceId、UserContext
│  ├─ config/       拦截器、密码编码器
│  ├─ controller/   参数与返回
│  ├─ service/      业务、事务、槽位计算
│  ├─ domain/       实体、状态机
│  ├─ mapper/       MyBatis 注解 SQL
│  └─ bootstrap/    演示数据
├─ src/main/resources/schema.sql        MySQL 建表（可重复执行）
├─ src/test/resources/schema-h2.sql     H2 测试建表
├─ scripts/         启动脚本 + 冒烟 + 并发验证
└─ docs/adr/        设计决策记录
```

---

## 下一步

- [ ] JWT 替换服务端 session（无状态、可水平扩展）
- [ ] 15 分钟未确认自动取消（`@Scheduled` → 延迟队列）
- [ ] 候补队列（Redis ZSet），取消后自动补位
- [ ] Redis 缓存资源详情 + 分布式限流
- [ ] Docker Compose + Nginx + HTTPS 部署到云服务器
- [ ] Prometheus + Grafana 监控，k6 正式压测并记录调优前后对比

// 端到端冒烟测试：真实 HTTP + 真实 MySQL
// 运行：node scripts/smoke.mjs
import assert from 'node:assert/strict';

const BASE = process.env.BASE_URL || 'http://127.0.0.1:8080';

async function call(method, path, body, token) {
  const res = await fetch(BASE + path, {
    method,
    headers: {
      'Content-Type': 'application/json',
      ...(token ? { Authorization: `Bearer ${token}` } : {}),
    },
    body: body === undefined ? undefined : JSON.stringify(body),
  });
  const json = await res.json().catch(() => ({}));
  return { status: res.status, body: json };
}

const day = new Intl.DateTimeFormat('en-CA', {
  timeZone: 'Asia/Shanghai',
  year: 'numeric',
  month: '2-digit',
  day: '2-digit',
}).format(new Date(Date.now() + 24 * 3600 * 1000));

const startAt = `${day}T10:00:00`;
const endAt = `${day}T11:00:00`;
const log = (label, value) => console.log(label.padEnd(34), value);

console.log(`\n=== 冒烟测试 ${day} 10:00-11:00 ===\n`);

// 1. 登录
const adminLogin = await call('POST', '/api/auth/login', { username: 'admin', password: '123456' });
assert.equal(adminLogin.status, 200, JSON.stringify(adminLogin.body));
const adminToken = adminLogin.body.data.token;
log('1. admin 登录', `token=${adminToken.slice(0, 8)}...`);

const bobLogin = await call('POST', '/api/auth/login', { username: 'bob', password: '123456' });
assert.equal(bobLogin.status, 200);
const bobToken = bobLogin.body.data.token;
log('2. bob 登录', `userId=${bobLogin.body.data.userId}`);

// 2. 资源与时段
const resources = await call('GET', '/api/resources', undefined, adminToken);
assert.equal(resources.status, 200);
log('3. 资源数量', resources.body.data.length);
const resourceId = resources.body.data[0].id;
const slotsBefore = await call('GET', `/api/resources/${resourceId}/slots?date=${day}`, undefined, adminToken);
assert.equal(slotsBefore.status, 200);
log('4. 当天时段数', slotsBefore.body.data.length);
log('   10:00 是否空闲', slotsBefore.body.data.find((s) => s.start === startAt)?.available);

// 3. 下单
const requestId = `smoke-${Date.now()}`;
const created = await call('POST', '/api/reservations',
  { resourceId, startAt, endAt, requestId }, adminToken);
assert.equal(created.status, 200, JSON.stringify(created.body));
log('5. admin 下单', `id=${created.body.data.id} status=${created.body.data.status}`);

// 4. 幂等：同一个 requestId 再来一次
const again = await call('POST', '/api/reservations',
  { resourceId, startAt, endAt, requestId }, adminToken);
assert.equal(again.status, 200);
assert.equal(again.body.data.id, created.body.data.id);
log('6. 幂等重放', `id 不变 = ${again.body.data.id}`);

// 5. bob 抢同一时段
const conflict = await call('POST', '/api/reservations',
  { resourceId, startAt, endAt, requestId: `smoke-bob-${Date.now()}` }, bobToken);
assert.equal(conflict.status, 409, JSON.stringify(conflict.body));
log('7. bob 抢同一时段', `${conflict.status} ${conflict.body.message}`);

// 6. 取消后释放
const cancelled = await call('POST', `/api/reservations/${created.body.data.id}/cancel`, undefined, adminToken);
assert.equal(cancelled.status, 200);
assert.equal(cancelled.body.data.status, 'CANCELLED');
log('8. admin 取消', cancelled.body.data.status);

const bobRetry = await call('POST', '/api/reservations',
  { resourceId, startAt, endAt, requestId: `smoke-bob-retry-${Date.now()}` }, bobToken);
assert.equal(bobRetry.status, 200, JSON.stringify(bobRetry.body));
log('9. bob 再抢（应成功）', `id=${bobRetry.body.data.id}`);

// 7. 越权取消
const forbidden = await call('POST', `/api/reservations/${bobRetry.body.data.id}/cancel`, undefined, adminToken);
assert.equal(forbidden.status, 404);
log('10. 越权取消', `${forbidden.status} ${forbidden.body.message}`);

// 8. 未带 token
const noToken = await call('GET', '/api/resources');
assert.equal(noToken.status, 401);
log('11. 未登录访问', `${noToken.status} ${noToken.body.message}`);

console.log('\n=== 全部通过 ===\n');

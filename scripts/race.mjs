// 并发抢占同一个时段：N 个请求同时打到真实服务，只允许 1 个成功
// 运行：node scripts/race.mjs [并发数]
import assert from 'node:assert/strict';

const BASE = process.env.BASE_URL || 'http://127.0.0.1:8080';
const N = Number(process.argv[2] || 30);

const dayString = (offset) => new Intl.DateTimeFormat('en-CA', {
  timeZone: 'Asia/Shanghai', year: 'numeric', month: '2-digit', day: '2-digit',
}).format(new Date(Date.now() + offset * 24 * 3600 * 1000));

async function post(path, body, token) {
  const t0 = performance.now();
  const res = await fetch(BASE + path, {
    method: 'POST',
    headers: { 'Content-Type': 'application/json', Authorization: `Bearer ${token}` },
    body: JSON.stringify(body),
  });
  const json = await res.json().catch(() => ({}));
  return { status: res.status, body: json, ms: performance.now() - t0 };
}

const login = await post('/api/auth/login', { username: 'admin', password: '123456' }, 'ignored');
const token = login.body.data.token;
const resourceId = (await (await fetch(`${BASE}/api/resources`, {
  headers: { Authorization: `Bearer ${token}` },
})).json()).data[0].id;

// 自动找一个「连续两格都空闲」的时段，避免重复运行撞上已占用的时间
let target = null;
for (let offset = 1; offset <= 7 && !target; offset++) {
  const day = dayString(offset);
  const slots = (await (await fetch(`${BASE}/api/resources/${resourceId}/slots?date=${day}`, {
    headers: { Authorization: `Bearer ${token}` },
  })).json()).data;
  for (let i = 0; i < slots.length - 1; i++) {
    if (slots[i].available && slots[i + 1].available && slots[i + 1].start === slots[i].end) {
      target = { startAt: slots[i].start, endAt: slots[i + 1].end };
      break;
    }
  }
}
assert.ok(target, '未来 7 天找不到连续 1 小时的空闲时段');

console.log(`\n=== ${N} 个请求同时抢 ${target.startAt} ~ ${target.endAt} ===\n`);

const results = await Promise.all(
  Array.from({ length: N }, (_, i) =>
    post('/api/reservations', {
      resourceId,
      startAt: target.startAt,
      endAt: target.endAt,
      requestId: `race-${Date.now()}-${i}`,
    }, token)),
);

const ok = results.filter((r) => r.status === 200);
const conflict = results.filter((r) => r.status === 409);
const other = results.filter((r) => r.status !== 200 && r.status !== 409);
const latencies = results.map((r) => r.ms).sort((a, b) => a - b);
const pct = (p) => latencies[Math.min(latencies.length - 1, Math.floor((latencies.length * p) / 100))].toFixed(0);

console.log(`成功 (200)      : ${ok.length}`);
console.log(`冲突 (409)      : ${conflict.length}`);
console.log(`其他错误        : ${other.length} ${other.map((r) => `${r.status}:${r.body.message}`).join(',')}`);
console.log(`延迟 p50/p95/p99: ${pct(50)} / ${pct(95)} / ${pct(99)} ms`);
console.log(`占用时段        : ${ok.map((r) => `${r.body.data.startAt} ~ ${r.body.data.endAt}`).join(', ')}`);

assert.equal(ok.length, 1, `应该只有 1 个成功，实际 ${ok.length}`);
assert.equal(conflict.length, N - 1, `其余应该都是 409，实际 ${conflict.length}`);
assert.equal(other.length, 0);

console.log('\n=== 通过：0 超卖 ===\n');

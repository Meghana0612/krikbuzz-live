// Usage: ADMIN_EMAIL=.. ADMIN_PASSWORD=.. node scripts/contract-test.mjs [baseUrl]   (Node 22+)
import assert from 'node:assert/strict'
const base = process.argv[2] ?? 'http://localhost:8080'

async function call(method, path, body, token) {
  const r = await fetch(base + path, {
    method,
    headers: { 'Content-Type': 'application/json', ...(token && { Authorization: `Bearer ${token}` }) },
    body: body && JSON.stringify(body),
  })
  return { status: r.status, body: await r.json().catch(() => null) }
}
const check = (name, ok, detail) => {
  assert.ok(ok, `${name}: ${JSON.stringify(detail)}`)
  console.log('PASS', name)
}

let r = await call('GET', '/api/health')
check('health', r.body?.status === 'ok', r)

const user = { email: `t${Date.now()}@example.com`, password: 'secret123', name: 'Tester' }
r = await call('POST', '/api/auth/signup', user)
check('signup', r.body?.token && r.body.user.role === 'fan', r)
r = await call('POST', '/api/auth/login', user)
check('login', r.body?.token, r)
const token = r.body.token

r = await call('GET', '/api/matches')
check('matches', r.body.matches.some((m) => m.id === 'demo'), r)
r = await call('GET', '/api/matches/demo/balls?since=0')
const seqs = r.body.balls.map((b) => b.seq)
check('balls are sequential', seqs.every((s, i) => i === 0 || s === seqs[i - 1] + 1), seqs.slice(-5))

check('predict needs login', (await call('POST', '/api/matches/demo/predictions', {})).status === 401)
const last = r.body.balls.at(-1)
const pick = last && last.over < 20 ? { innings: last.innings, over: last.over + 1 } : { innings: 2, over: 20 }
r = await call('POST', '/api/matches/demo/predictions', { ...pick, bucket: '6-10' }, token)
check('prediction accepted', r.status === 201, r)
r = await call('POST', '/api/matches/demo/predictions', { ...pick, bucket: '0-5' }, token)
check('no double prediction', r.status === 409, r)
check('leaderboard', (await call('GET', '/api/matches/demo/leaderboard')).status === 200)

r = await call('POST', '/api/matches/demo/chat', { text: 'What a match' }, token)
check('chat', r.status === 201, r)
r = await call('POST', '/api/matches/demo/chat', { text: 'you idiot' }, token)
check('abuse blocked', r.status === 422, r)
const burst = []
for (let i = 0; i < 6; i++) burst.push((await call('POST', '/api/matches/demo/chat', { text: `go ${i}` }, token)).status)
check('rate limit', burst.includes(429), burst)

r = await call('POST', '/api/matches/demo/ask', { question: 'Who is the top scorer?' }, token)
check('ask answers', typeof r.body?.answer === 'string', r)
r = await call('POST', '/api/matches/demo/ask', { question: 'Who will win?' }, token)
check('ask refuses', r.body.answer.startsWith("I can't answer"), r)

check('fan cannot simulate', (await call('POST', '/api/matches/demo/simulate', {}, token)).status === 403)
if (process.env.ADMIN_EMAIL) {
  const admin = await call('POST', '/api/auth/login', { email: process.env.ADMIN_EMAIL, password: process.env.ADMIN_PASSWORD })
  r = await call('POST', '/api/matches/demo/simulate', {}, admin.body.token)
  check('admin can simulate', r.status === 200, r)
}

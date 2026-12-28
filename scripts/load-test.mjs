// 50 fans, then a disconnect and replay. Usage: node scripts/load-test.mjs [baseUrl ...]   (Node 22+)
// Pass two base URLs to spread fans over two instances.
const bases = process.argv.slice(2).length ? process.argv.slice(2) : ['http://localhost:8080']
const CLIENTS = Number(process.env.CLIENTS ?? 50)
const SECONDS = Number(process.env.SECONDS ?? 30)
const sleep = (ms) => new Promise((r) => setTimeout(r, ms))

async function head(base) {
  const r = await (await fetch(`${base}/api/matches`)).json()
  return r.matches.find((m) => m.id === 'demo').lastSeq
}

function fan(base, since) {
  const got = new Map()
  const ws = new WebSocket(`${base.replace(/^http/, 'ws')}/ws?matchId=demo&since=${since}`)
  ws.onmessage = (e) => {
    const m = JSON.parse(e.data)
    if (m.type === 'ball') got.set(m.seq, Date.now())
  }
  ws.onerror = () => console.error('socket error')
  return { ws, got }
}

const start = await head(bases[0])
const fans = Array.from({ length: CLIENTS }, (_, i) => fan(bases[i % bases.length], start))
await sleep(SECONDS * 1000)
const end = await head(bases[0])
await sleep(1500)

let missing = 0
let worst = 0
for (let seq = start + 1; seq <= end; seq++) {
  const times = fans.map((f) => f.got.get(seq)).filter(Boolean)
  missing += CLIENTS - times.length
  if (times.length) worst = Math.max(worst, Math.max(...times) - Math.min(...times))
}
console.log(`${CLIENTS} fans, ${end - start} balls, missing deliveries: ${missing}, worst spread between fans: ${worst} ms`)
fans.forEach((f) => f.ws.close())

await sleep(8000)
const back = fan(bases[0], end)
await sleep(4000)
const seqs = [...back.got.keys()]
const replayed = seqs.length >= 3 && seqs.every((s, i) => s === end + 1 + i)
console.log(`reconnect replay from ${end}: ${seqs.length} balls, in order with no gaps: ${replayed}`)
back.ws.close()
process.exit(end > start && missing === 0 && worst < 1000 && replayed ? 0 : 1)

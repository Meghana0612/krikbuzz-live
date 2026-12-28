import { useCallback, useEffect, useState } from 'react'
import { api } from '../api/client.js'
import { nextOver } from '../lib/feed.js'

export default function Predict({ matchId, session, balls, boardVersion, cycle, onExpired }) {
  const [mine, setMine] = useState([])
  const [board, setBoard] = useState(null)
  const [error, setError] = useState('')
  const target = nextOver(balls)
  const token = session?.token
  const picked = target && mine.find((p) => p.innings === target.innings && p.over === target.over)

  const load = useCallback(() => {
    api(`/matches/${matchId}/leaderboard`)
      .then((d) => setBoard(d.leaderboard))
      .catch((e) => setError(e.message))
    if (token) {
      api(`/matches/${matchId}/predictions/me`, { token })
        .then((d) => setMine(d.predictions))
        .catch((e) => e.status === 401 && onExpired())
    }
  }, [matchId, token, onExpired])

  useEffect(load, [load, boardVersion, cycle])

  async function predict(bucket) {
    setError('')
    try {
      await api(`/matches/${matchId}/predictions`, { token, body: { ...target, bucket } })
    } catch (e) {
      setError(e.message)
    }
    load()
  }

  const scored = mine.filter((p) => p.points !== null).slice(0, 5)
  return (
    <>
      {session && target && (
        <fieldset className="buckets" disabled={Boolean(picked)}>
          <legend>Runs in over {target.over} of innings {target.innings}</legend>
          {['0-5', '6-10', '11+'].map((b) => (
            <button key={b} type="button" aria-pressed={picked?.bucket === b} onClick={() => predict(b)}>{b}</button>
          ))}
        </fieldset>
      )}
      <p role="status">{picked ? `Locked in: ${picked.bucket}` : 'Picks close when the over starts.'}</p>
      {error && <p role="alert" className="error">{error}</p>}
      {scored.length > 0 && (
        <ul>{scored.map((p) => <li key={`${p.innings}-${p.over}`}>Over {p.over}: you picked {p.bucket}, {p.points} points</li>)}</ul>
      )}
      <h3>Leaderboard</h3>
      {board === null ? <p>Loading the leaderboard…</p> : board.length === 0 ? <p>No picks yet. Be the first.</p> : (
        <table>
          <thead><tr><th scope="col">Rank</th><th scope="col">Fan</th><th scope="col">Points</th></tr></thead>
          <tbody>{board.map((r, i) => <tr key={r.userId}><td>{i + 1}</td><td>{r.name}</td><td>{r.points}</td></tr>)}</tbody>
        </table>
      )}
    </>
  )
}

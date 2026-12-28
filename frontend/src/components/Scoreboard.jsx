import { chip } from '../lib/feed.js'

const TEAMS = { 1: 'Mumbai Monsoons', 2: 'Hyderabad Falcons' }

export default function Scoreboard({ balls }) {
  const last = balls.at(-1)
  if (!last) return <section className="board"><p>Waiting for the first ball.</p></section>
  const thisOver = balls.filter((b) => b.innings === last.innings && b.over === last.over)
  const target = last.innings === 2
    ? (balls.findLast((b) => b.innings === 1)?.score.runs ?? 0) + 1
    : null
  const call = last.wicket ? `Wicket. ${last.batter} is out.` : last.runsBat >= 4 ? `${last.runsBat} by ${last.batter}.` : ''

  return (
    <section className="board" aria-label="Scoreboard">
      <h2>{TEAMS[last.innings]}</h2>
      <p className="score">
        <strong>{last.score.runs}/{last.score.wickets}</strong>
        <span>{last.score.overs} overs, run rate {last.score.runRate.toFixed(2)}</span>
      </p>
      {target && <p>{target > last.score.runs ? `Need ${target - last.score.runs} to win, target ${target}` : 'Target reached'}</p>}
      <p>{last.batter} facing {last.bowler}</p>
      <ol className="over" aria-label={`Over ${last.over}`}>
        {thisOver.map((b) => {
          const c = chip(b)
          return <li key={b.seq} className={`chip ${c.kind}`} aria-label={c.spoken}>{c.label}</li>
        })}
      </ol>
      <p className="sr-only" aria-live="polite">{call}</p>
    </section>
  )
}

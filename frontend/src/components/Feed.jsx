import { chip } from '../lib/feed.js'

export default function Feed({ balls, summaries }) {
  if (!balls.length) return <p>No balls yet. They appear here as they are bowled.</p>
  return (
    <>
      {summaries.map((s) => (
        <article key={s.innings} className="summary">
          <h3>Innings {s.innings} summary</h3>
          <p>{s.text}</p>
        </article>
      ))}
      <ol className="feed">
        {balls.slice(-60).reverse().map((b) => {
          const c = chip(b)
          return (
            <li key={b.seq}>
              <span className={`chip ${c.kind}`} aria-label={c.spoken}>{c.label}</span>
              <div>
                <small>Innings {b.innings}, over {b.over}, ball {b.ball}</small>
                <p>{b.commentary}</p>
              </div>
            </li>
          )
        })}
      </ol>
    </>
  )
}

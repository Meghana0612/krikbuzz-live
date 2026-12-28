import { useCallback, useState } from 'react'
import { useLiveMatch } from './hooks/useLiveMatch.js'
import Scoreboard from './components/Scoreboard.jsx'
import Feed from './components/Feed.jsx'
import Predict from './components/Predict.jsx'
import Chat from './components/Chat.jsx'
import Ask from './components/Ask.jsx'
import AuthForm from './components/AuthForm.jsx'

const MATCH = 'demo'
const TABS = ['Feed', 'Predict', 'Chat', 'Ask']
const STATUS = { loading: 'Connecting', live: 'Live', reconnecting: 'Reconnecting', offline: 'Offline, showing the last scorecard', error: 'Server unreachable' }

function savedSession() {
  try {
    return JSON.parse(localStorage.getItem('kb-session'))
  } catch {
    return null
  }
}

export default function App() {
  const [tab, setTab] = useState('Feed')
  const [session, setSession] = useState(savedSession)
  const [boardVersion, setBoardVersion] = useState(0)
  const { state, status, retry } = useLiveMatch(MATCH, (msg) => {
    if (msg.type === 'leaderboard') setBoardVersion((v) => v + 1)
  })

  const auth = useCallback((next) => {
    setSession(next)
    if (next) localStorage.setItem('kb-session', JSON.stringify(next))
    else localStorage.removeItem('kb-session')
  }, [])
  const expire = useCallback(() => auth(null), [auth])

  function arrows(event) {
    const step = { ArrowRight: 1, ArrowLeft: -1 }[event.key]
    if (!step) return
    const next = TABS[(TABS.indexOf(tab) + step + TABS.length) % TABS.length]
    setTab(next)
    document.getElementById(`tab-${next}`).focus()
  }

  const needsLogin = !session && tab !== 'Feed'
  const shared = { matchId: MATCH, session, onExpired: expire }
  return (
    <>
      <header>
        <h1>Krikbuzz Live</h1>
        <span role="status" className={`pill ${status}`}>{STATUS[status]}</span>
        {session && <button type="button" className="link" onClick={expire}>Log out {session.user.name}</button>}
      </header>
      <main>
        {status === 'error' && (
          <p role="alert" className="error">Cannot reach the match server. <button type="button" onClick={retry}>Try again</button></p>
        )}
        {status === 'loading' ? <p>Loading the match…</p> : <Scoreboard balls={state.balls} />}
        <div role="tablist" aria-label="Match centre" className="tabs" onKeyDown={arrows}>
          {TABS.map((t) => (
            <button key={t} id={`tab-${t}`} role="tab" type="button" aria-selected={tab === t} aria-controls="panel" tabIndex={tab === t ? 0 : -1} onClick={() => setTab(t)}>{t}</button>
          ))}
        </div>
        <div id="panel" role="tabpanel" aria-labelledby={`tab-${tab}`}>
          {tab === 'Feed' && <Feed balls={state.balls} summaries={state.summaries} />}
          {tab === 'Predict' && <Predict {...shared} balls={state.balls} cycle={state.cycle} boardVersion={boardVersion} />}
          {tab === 'Chat' && <Chat {...shared} messages={state.chat} />}
          {tab === 'Ask' && session && <Ask {...shared} />}
          {needsLogin && <AuthForm onAuth={auth} />}
        </div>
      </main>
    </>
  )
}

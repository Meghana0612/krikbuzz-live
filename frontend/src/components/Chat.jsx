import { useState } from 'react'
import { api } from '../api/client.js'

export default function Chat({ matchId, session, messages, onExpired }) {
  const [text, setText] = useState('')
  const [error, setError] = useState('')
  const [busy, setBusy] = useState(false)

  async function send(event) {
    event.preventDefault()
    if (!text.trim()) return
    setBusy(true)
    setError('')
    try {
      await api(`/matches/${matchId}/chat`, { token: session.token, body: { text } })
      setText('')
    } catch (e) {
      if (e.status === 401) onExpired()
      setError(e.message)
    }
    setBusy(false)
  }

  return (
    <>
      {session && (
        <form onSubmit={send} className="row">
          <input aria-label="Message" value={text} maxLength="300" onChange={(e) => setText(e.target.value)} placeholder="Say something about the match" />
          <button disabled={busy}>Send</button>
        </form>
      )}
      {error && <p role="alert" className="error">{error}</p>}
      {messages.length === 0 ? <p>The stand is quiet. Start the chat.</p> : (
        <ul className="chat" role="log" aria-label="Fan chat, newest first">
          {[...messages].reverse().map((m, i) => <li key={`${m.ts}-${i}`}><b>{m.name}</b> {m.text}</li>)}
        </ul>
      )}
    </>
  )
}

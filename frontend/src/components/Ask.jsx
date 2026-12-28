import { useState } from 'react'
import { api } from '../api/client.js'

const Recognition = window.SpeechRecognition ?? window.webkitSpeechRecognition

export default function Ask({ matchId, session, onExpired }) {
  const [question, setQuestion] = useState('')
  const [answer, setAnswer] = useState('')
  const [busy, setBusy] = useState(false)
  const [listening, setListening] = useState(false)

  async function ask(q) {
    if (!q.trim()) return
    setBusy(true)
    try {
      setAnswer((await api(`/matches/${matchId}/ask`, { token: session.token, body: { question: q } })).answer)
    } catch (e) {
      if (e.status === 401) onExpired()
      setAnswer(e.message)
    }
    setBusy(false)
  }

  function listen() {
    const r = new Recognition()
    r.lang = 'en-IN'
    r.onresult = (e) => {
      const said = e.results[0][0].transcript
      setQuestion(said)
      ask(said)
    }
    r.onend = () => setListening(false)
    setListening(true)
    r.start()
  }

  return (
    <>
      <form className="row" onSubmit={(e) => { e.preventDefault(); ask(question) }}>
        <input aria-label="Question about the match" value={question} maxLength="200" onChange={(e) => setQuestion(e.target.value)} placeholder="Who is the top scorer?" />
        <button disabled={busy}>Ask</button>
        {Recognition && <button type="button" onClick={listen} disabled={listening}>{listening ? 'Listening…' : 'Speak'}</button>}
      </form>
      <p role="status" className="answer">{busy ? 'Checking the scorebook…' : answer}</p>
    </>
  )
}

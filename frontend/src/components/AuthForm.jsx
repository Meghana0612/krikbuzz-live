import { useState } from 'react'
import { api } from '../api/client.js'

export default function AuthForm({ onAuth }) {
  const [mode, setMode] = useState('login')
  const [error, setError] = useState('')
  const [busy, setBusy] = useState(false)
  const signup = mode === 'signup'

  async function submit(event) {
    event.preventDefault()
    setBusy(true)
    setError('')
    try {
      onAuth(await api(`/auth/${mode}`, { body: Object.fromEntries(new FormData(event.target)) }))
    } catch (e) {
      setError(e.message)
      setBusy(false)
    }
  }

  return (
    <form onSubmit={submit} className="stack">
      <h3>{signup ? 'Create your account' : 'Log in to join in'}</h3>
      {signup && <label>Name<input name="name" required maxLength="60" autoComplete="name" /></label>}
      <label>Email<input name="email" type="email" required autoComplete="email" /></label>
      <label>Password<input name="password" type="password" required minLength="6" autoComplete={signup ? 'new-password' : 'current-password'} /></label>
      {error && <p role="alert" className="error">{error}</p>}
      <button disabled={busy}>{signup ? 'Sign up' : 'Log in'}</button>
      <button type="button" className="link" onClick={() => setMode(signup ? 'login' : 'signup')}>
        {signup ? 'I already have an account' : 'Create a new account'}
      </button>
    </form>
  )
}

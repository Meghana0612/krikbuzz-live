import { useEffect, useReducer, useRef, useState } from 'react'
import { api, socketUrl } from '../api/client.js'
import { empty, feedReducer } from '../lib/feed.js'

const CACHE = 'kb-scorecard'

/** Loads a snapshot, then follows the socket. Every reconnect sends the last seq, so no ball is lost. */
export function useLiveMatch(matchId, onEvent) {
  const [state, dispatch] = useReducer(feedReducer, empty)
  const [status, setStatus] = useState('loading') // loading | live | reconnecting | offline | error
  const [attempt, setAttempt] = useState(0)
  const lastSeq = useRef(0)
  const eventRef = useRef(onEvent)
  eventRef.current = onEvent

  useEffect(() => {
    let socket, retry, watchdog
    let closed = false
    let delay = 500

    const receive = (msg) => {
      if (msg.type === 'ball') lastSeq.current = Math.max(lastSeq.current, msg.seq)
      dispatch(msg)
      eventRef.current?.(msg)
    }

    const connect = () => {
      socket = new WebSocket(socketUrl(matchId, lastSeq.current))
      // Balls arrive every few seconds, so silence means a dead connection.
      const arm = () => {
        clearTimeout(watchdog)
        watchdog = setTimeout(() => socket.close(), 12000)
      }
      arm()
      socket.onopen = () => {
        delay = 500
        setStatus('live')
        api(`/matches/${matchId}/chat`).then((d) => dispatch({ type: 'chatHistory', messages: d.messages })).catch(() => {})
      }
      socket.onmessage = (e) => {
        arm()
        receive(JSON.parse(e.data))
      }
      socket.onclose = () => {
        clearTimeout(watchdog)
        if (closed) return
        setStatus(navigator.onLine ? 'reconnecting' : 'offline')
        retry = setTimeout(connect, delay)
        delay = Math.min(delay * 2, 8000)
      }
    }

    api(`/matches/${matchId}`)
      .then((snapshot) => {
        if (closed) return
        lastSeq.current = snapshot.balls.at(-1)?.seq ?? 0
        dispatch({ type: 'snapshot', ...snapshot })
        connect()
      })
      .catch(() => {
        if (closed) return
        const cached = localStorage.getItem(CACHE)
        if (cached) dispatch({ type: 'snapshot', ...JSON.parse(cached) })
        setStatus(cached ? 'offline' : 'error')
        retry = setTimeout(() => setAttempt((n) => n + 1), 5000)
      })

    return () => {
      closed = true
      clearTimeout(retry)
      clearTimeout(watchdog)
      socket?.close()
    }
  }, [matchId, attempt])

  useEffect(() => {
    if (!state.balls.length) return
    try {
      const { cycle, balls, summaries } = state
      localStorage.setItem(CACHE, JSON.stringify({ cycle, balls, summaries }))
    } catch {
      // storage full or blocked: offline scorecard is simply unavailable
    }
  }, [state])

  return { state, status, retry: () => setAttempt((n) => n + 1) }
}

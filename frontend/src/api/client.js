export const API_URL = import.meta.env.VITE_API_URL ?? 'http://localhost:8080'

export async function api(path, { token, body } = {}) {
  let response
  try {
    response = await fetch(`${API_URL}/api${path}`, {
      method: body ? 'POST' : 'GET',
      headers: {
        ...(body && { 'Content-Type': 'application/json' }),
        ...(token && { Authorization: `Bearer ${token}` }),
      },
      body: body && JSON.stringify(body),
    })
  } catch {
    throw Object.assign(new Error('No connection. Check your network and try again.'), { status: 0 })
  }
  const data = await response.json().catch(() => ({}))
  if (!response.ok) {
    throw Object.assign(new Error(data.error ?? 'Something went wrong. Try again.'), { status: response.status })
  }
  return data
}

export function socketUrl(matchId, since) {
  const url = new URL('/ws', API_URL || window.location.origin)
  url.protocol = url.protocol === 'https:' ? 'wss:' : 'ws:'
  url.searchParams.set('matchId', matchId)
  url.searchParams.set('since', since)
  return url.href
}

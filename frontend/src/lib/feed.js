export const empty = { cycle: 0, lastSeq: 0, balls: [], summaries: [], chat: [] }

export function feedReducer(state, msg) {
  switch (msg.type) {
    case 'snapshot': {
      const balls = msg.balls
      return { ...state, cycle: msg.cycle, balls, summaries: msg.summaries, lastSeq: balls.at(-1)?.seq ?? state.lastSeq }
    }
    case 'ball': {
      if (msg.seq <= state.lastSeq) return state // duplicate after a reconnect
      const newMatch = msg.cycle !== state.cycle
      return {
        ...state,
        cycle: msg.cycle,
        lastSeq: msg.seq,
        balls: newMatch ? [msg] : [...state.balls, msg],
        summaries: newMatch ? [] : state.summaries,
      }
    }
    case 'commentary':
      return { ...state, balls: state.balls.map((b) => (b.seq === msg.seq ? { ...b, commentary: msg.text } : b)) }
    case 'summary':
      return { ...state, summaries: [...state.summaries.filter((s) => s.innings !== msg.innings), msg] }
    case 'chatHistory':
      return { ...state, chat: msg.messages }
    case 'chat':
      return { ...state, chat: [...state.chat, msg].slice(-100) }
    default:
      return state
  }
}

/** The over fans can still predict, given the latest ball. */
export function nextOver(balls) {
  const last = balls.at(-1)
  if (!last) return { innings: 1, over: 1 }
  const legalInOver = last.extraType === 'wide' || last.extraType === 'noball' ? last.ball - 1 : last.ball
  const inningsEnded = last.score.wickets >= 10 || (last.over === 20 && legalInOver === 6)
  if (inningsEnded) return last.innings === 1 ? { innings: 2, over: 1 } : null
  return last.over < 20 ? { innings: last.innings, over: last.over + 1 } : null
}

export function chip(ball) {
  if (ball.wicket) return { label: 'W', kind: 'wicket', spoken: 'wicket' }
  if (ball.extraType === 'wide') return { label: 'Wd', kind: 'extra', spoken: 'wide' }
  if (ball.extraType === 'noball') return { label: 'Nb', kind: 'extra', spoken: 'no ball' }
  const kind = ball.runsBat === 4 ? 'four' : ball.runsBat === 6 ? 'six' : 'run'
  return { label: String(ball.runs), kind, spoken: `${ball.runs} runs` }
}

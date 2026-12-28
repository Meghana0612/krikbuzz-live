import test from 'node:test'
import assert from 'node:assert/strict'
import { empty, feedReducer, nextOver } from '../src/lib/feed.js'

const ball = (seq, extra = {}) => ({
  type: 'ball', seq, cycle: 1, innings: 1, over: 1, ball: 1, score: { wickets: 0 }, ...extra,
})

test('ignores duplicates and keeps order', () => {
  const s = [ball(1), ball(2), ball(2), ball(1)].reduce(feedReducer, empty)
  assert.deepEqual(s.balls.map((b) => b.seq), [1, 2])
})

test('a new match cycle clears the old scorecard but keeps counting', () => {
  const s = [ball(1), ball(2, { cycle: 2 })].reduce(feedReducer, empty)
  assert.deepEqual(s.balls.map((b) => b.seq), [2])
  assert.equal(s.lastSeq, 2)
})

test('late commentary replaces the line on its ball', () => {
  const s = [ball(1), { type: 'commentary', seq: 1, text: 'Lovely' }].reduce(feedReducer, empty)
  assert.equal(s.balls[0].commentary, 'Lovely')
})

test('works out which over can be predicted', () => {
  assert.deepEqual(nextOver([]), { innings: 1, over: 1 })
  assert.deepEqual(nextOver([ball(1, { over: 3 })]), { innings: 1, over: 4 })
  assert.deepEqual(nextOver([ball(1, { over: 20, ball: 6 })]), { innings: 2, over: 1 })
  assert.equal(nextOver([ball(1, { innings: 2, over: 20 })]), null)
})

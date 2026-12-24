import { describe, expect, it } from 'vitest'
import { arcadeReducer, createArcadeState, evaluateCipherClues } from './arcadeGames'

describe('browser arcade games', () => {
  it('scores taps with rising combo multipliers and records a milestone', () => {
    let state = createArcadeState('tap')
    for (let index = 0; index < 10; index += 1) state = arcadeReducer(state, { type: 'tap' })
    expect(state.tapCount).toBe(10)
    expect(state.score).toBe(15) // 5×1 + 5×2
    expect(state.status).toContain('milestone')
    expect(state.lastEvent).toBe('win')
  })

  it('blocks a tic-tac-toe move after the board is occupied and tracks winning lines', () => {
    const state = createArcadeState('tic-tac-toe')
    const next = arcadeReducer(state, { type: 'tic', index: 0 })
    expect(next.board.filter(Boolean).length).toBe(2)
    expect(arcadeReducer(next, { type: 'tic', index: 0 })).toEqual(next)

    const winSetup = { ...createArcadeState('tic-tac-toe'), board: ['X', 'X', null, 'O', 'O', null, null, null, null] as Array<'X' | 'O' | null> }
    const won = arcadeReducer(winSetup, { type: 'tic', index: 2 })
    expect(won.winner).toBe('X')
    expect(won.winningLine).toEqual([0, 1, 2])
    expect(won.score).toBe(3)
  })

  it('narrows higher or lower around the fixed secret', () => {
    const next = arcadeReducer(createArcadeState('higher'), { type: 'higher', guess: 5 })
    expect(next.low).toBe(6)
    expect(next.high).toBe(10)
  })

  it('requires the memory sequence in order and grows on completion', () => {
    let state = createArcadeState('memory')
    state = arcadeReducer(state, { type: 'memory', value: 1 })
    state = arcadeReducer(state, { type: 'memory', value: 3 })
    state = arcadeReducer(state, { type: 'memory', value: 2 })
    expect(state.score).toBe(1)
    expect(state.memoryRound).toBe(2)
    expect(state.memorySequence.length).toBe(4)
  })

  it('solves a lights-out board with the final valid move', () => {
    let state = createArcadeState('lights-out')
    for (const index of [0, 1, 2, 3, 4, 5, 6, 7, 8]) state = arcadeReducer(state, { type: 'lights', index })
    expect(state.lights.every((light) => !light)).toBe(true)
    expect(state.score).toBe(1)
  })

  it('plays nim with optimal mod-4 computer replies and lets player win from 13', () => {
    let state = createArcadeState('nim')
    expect(state.nimStones).toBe(13)
    state = arcadeReducer(state, { type: 'nim', take: 1 }) // leaves 12, arcade takes 1 -> 11
    expect(state.nimStones).toBe(11)
    state = arcadeReducer(state, { type: 'nim', take: 3 }) // leaves 8, arcade takes 1 -> 7
    expect(state.nimStones).toBe(7)
    state = arcadeReducer(state, { type: 'nim', take: 3 }) // leaves 4, arcade takes 1 -> 3
    expect(state.nimStones).toBe(3)
    state = arcadeReducer(state, { type: 'nim', take: 3 }) // player wins!
    expect(state.nimOver).toBe(true)
    expect(state.nimWinner).toBe('player')
    expect(state.score).toBe(1)
  })

  it('evaluates cipher vault clues accurately and resolves victory on exact match', () => {
    expect(evaluateCipherClues('314', '314')).toEqual({ exact: 3, misplaced: 0 })
    expect(evaluateCipherClues('314', '143')).toEqual({ exact: 0, misplaced: 3 })
    expect(evaluateCipherClues('314', '341')).toEqual({ exact: 1, misplaced: 2 })
    expect(evaluateCipherClues('314', '222')).toEqual({ exact: 0, misplaced: 0 })

    let state = createArcadeState('cipher', 0) // secret '314'
    state = arcadeReducer(state, { type: 'cipherDigit', digit: '3' })
    state = arcadeReducer(state, { type: 'cipherDigit', digit: '2' })
    state = arcadeReducer(state, { type: 'cipherBackspace' })
    state = arcadeReducer(state, { type: 'cipherDigit', digit: '1' })
    state = arcadeReducer(state, { type: 'cipherDigit', digit: '4' })
    state = arcadeReducer(state, { type: 'cipherSubmit' })
    expect(state.cipherWon).toBe(true)
    expect(state.cipherOver).toBe(true)
    expect(state.score).toBe(6)
    expect(state.lastEvent).toBe('win')
  })
})

export type ArcadeGameId =
  | 'tap'
  | 'math'
  | 'tic-tac-toe'
  | 'higher'
  | 'memory'
  | 'rps'
  | 'lights-out'
  | 'sequence'
  | 'nim'
  | 'cipher'

export type CipherGuess = { guess: string; exact: number; misplaced: number }

export type ArcadeState = {
  id: ArcadeGameId
  score: number
  status: string
  lastEvent: 'idle' | 'good' | 'bad' | 'win'
  tapCount: number
  mathRound: number
  mathChoice: number | null
  board: Array<'X' | 'O' | null>
  turn: 'player' | 'computer'
  winner: 'X' | 'O' | 'draw' | null
  winningLine: number[] | null
  low: number
  high: number
  secret: number
  memorySequence: number[]
  memoryInput: number[]
  memoryRound: number
  rpsPlayer: string | null
  rpsComputer: string | null
  lights: boolean[]
  sequenceRound: number
  nimStones: number
  nimStart: number
  nimOver: boolean
  nimWinner: 'player' | 'arcade' | null
  cipherSecret: string
  cipherDraft: string
  cipherHistory: CipherGuess[]
  cipherWon: boolean
  cipherOver: boolean
}

export type ArcadeAction =
  | { type: 'reset'; id?: ArcadeGameId }
  | { type: 'tap' }
  | { type: 'math'; choice: number }
  | { type: 'tic'; index: number }
  | { type: 'higher'; guess: number }
  | { type: 'memory'; value: number }
  | { type: 'rps'; choice: string }
  | { type: 'lights'; index: number }
  | { type: 'sequence'; choice: number }
  | { type: 'nim'; take: 1 | 2 | 3 }
  | { type: 'cipherDigit'; digit: string }
  | { type: 'cipherBackspace' }
  | { type: 'cipherSubmit' }

export const mathRounds = [
  { prompt: '7 + 5', choices: [10, 11, 12, 13], answer: 12 },
  { prompt: '8 × 4', choices: [24, 28, 32, 36], answer: 32 },
  { prompt: '18 − 9', choices: [7, 8, 9, 10], answer: 9 },
  { prompt: '24 ÷ 6', choices: [3, 4, 5, 6], answer: 4 },
]

export const sequenceRounds = [
  { shown: [2, 4, 6, 8], choices: [9, 10, 11, 12], answer: 10 },
  { shown: [3, 6, 9, 12], choices: [14, 15, 16, 18], answer: 15 },
  { shown: [1, 4, 9, 16], choices: [20, 24, 25, 27], answer: 25 },
  { shown: [1, 1, 2, 3, 5], choices: [6, 7, 8, 9], answer: 8 },
]

const cipherCodes = ['314', '241', '423', '132']
const winningLines = [[0, 1, 2], [3, 4, 5], [6, 7, 8], [0, 3, 6], [1, 4, 7], [2, 5, 8], [0, 4, 8], [2, 4, 6]]

export function evaluateCipherClues(secret: string, guess: string): { exact: number; misplaced: number } {
  let exact = 0
  const remS: Record<string, number> = {}
  const remG: Record<string, number> = {}
  for (let i = 0; i < secret.length; i += 1) {
    if (secret[i] === guess[i]) {
      exact += 1
    } else {
      remS[secret[i]] = (remS[secret[i]] ?? 0) + 1
      remG[guess[i]] = (remG[guess[i]] ?? 0) + 1
    }
  }
  const misplaced = Object.keys(remS).reduce((acc, k) => acc + Math.min(remS[k] ?? 0, remG[k] ?? 0), 0)
  return { exact, misplaced }
}

export function createArcadeState(id: ArcadeGameId = 'tap', roundSeed = 0): ArcadeState {
  return {
    id,
    score: 0,
    status: 'Ready when you are.',
    lastEvent: 'idle',
    tapCount: 0,
    mathRound: 0,
    mathChoice: null,
    board: Array(9).fill(null),
    turn: 'player',
    winner: null,
    winningLine: null,
    low: 1,
    high: 10,
    secret: 7,
    memorySequence: [1, 3, 2],
    memoryInput: [],
    memoryRound: 1,
    rpsPlayer: null,
    rpsComputer: null,
    lights: [true, false, true, false, true, false, true, false, true],
    sequenceRound: 0,
    nimStones: 13,
    nimStart: 13,
    nimOver: false,
    nimWinner: null,
    cipherSecret: cipherCodes[Math.abs(roundSeed) % cipherCodes.length],
    cipherDraft: '',
    cipherHistory: [],
    cipherWon: false,
    cipherOver: false,
  }
}

function findWinningLine(board: ArcadeState['board']): { winner: 'X' | 'O' | 'draw' | null; line: number[] | null } {
  for (const line of winningLines) {
    const [a, b, c] = line
    if (board[a] && board[a] === board[b] && board[a] === board[c]) {
      return { winner: board[a], line }
    }
  }
  return { winner: board.every(Boolean) ? 'draw' : null, line: null }
}

function computerMove(board: ArcadeState['board']): number | null {
  const open = board.map((cell, index) => cell ? -1 : index).filter((index) => index >= 0)
  if (!open.length) return null
  for (const index of open) {
    const test = [...board]; test[index] = 'O'
    if (findWinningLine(test).winner === 'O') return index
  }
  for (const index of open) {
    const test = [...board]; test[index] = 'X'
    if (findWinningLine(test).winner === 'X') return index
  }
  return open.includes(4) ? 4 : open[0]
}

export function arcadeReducer(state: ArcadeState, action: ArcadeAction): ArcadeState {
  if (action.type === 'reset') return createArcadeState(action.id ?? state.id, state.cipherHistory.length + state.tapCount + 1)
  switch (action.type) {
    case 'tap': {
      const count = state.tapCount + 1
      const mult = 1 + Math.min(3, Math.floor((count - 1) / 5))
      const milestone = count % 10 === 0
      return {
        ...state,
        tapCount: count,
        score: state.score + mult,
        lastEvent: milestone ? 'win' : 'good',
        status: milestone ? `Streak milestone · x${mult} combo (+${mult})` : mult > 1 ? `Combo x${mult} — +${mult} pts.` : 'Good. Keep the rhythm.',
      }
    }
    case 'math': {
      const round = mathRounds[state.mathRound % mathRounds.length]
      const correct = action.choice === round.answer
      return {
        ...state,
        score: state.score + (correct ? 1 : 0),
        mathRound: state.mathRound + 1,
        mathChoice: action.choice,
        lastEvent: correct ? 'good' : 'bad',
        status: correct ? 'Correct. Next prompt.' : `The answer was ${round.answer}.`,
      }
    }
    case 'tic': {
      if (state.winner || state.turn !== 'player' || state.board[action.index]) return state
      const playerBoard = [...state.board]; playerBoard[action.index] = 'X'
      const playerOutcome = findWinningLine(playerBoard)
      if (playerOutcome.winner) {
        return {
          ...state,
          board: playerBoard,
          winner: playerOutcome.winner,
          winningLine: playerOutcome.line,
          score: playerOutcome.winner === 'X' ? state.score + 3 : playerOutcome.winner === 'draw' ? state.score + 1 : state.score,
          lastEvent: playerOutcome.winner === 'X' ? 'win' : 'good',
          status: playerOutcome.winner === 'draw' ? 'Board locked. Draw (+1).' : 'You got three (+3).',
        }
      }
      const move = computerMove(playerBoard)
      if (move === null) {
        return { ...state, board: playerBoard, winner: 'draw', winningLine: null, score: state.score + 1, lastEvent: 'good', status: 'Board locked. Draw (+1).' }
      }
      const computerBoard = [...playerBoard]; computerBoard[move] = 'O'
      const computerOutcome = findWinningLine(computerBoard)
      return {
        ...state,
        board: computerBoard,
        turn: 'player',
        winner: computerOutcome.winner,
        winningLine: computerOutcome.line,
        lastEvent: computerOutcome.winner === 'O' ? 'bad' : 'good',
        status: computerOutcome.winner === 'O' ? 'The arcade found a line.' : 'Your move. Find the line.',
      }
    }
    case 'higher': {
      if (action.guess === state.secret) {
        return { ...state, score: state.score + 1, low: 1, high: 10, lastEvent: 'win', status: 'Found it. New range ready.' }
      }
      const nextLow = action.guess < state.secret ? Math.max(state.low, action.guess + 1) : state.low
      const nextHigh = action.guess > state.secret ? Math.min(state.high, action.guess - 1) : state.high
      return { ...state, low: nextLow, high: nextHigh, lastEvent: 'good', status: action.guess < state.secret ? 'Go higher ↑' : 'Go lower ↓' }
    }
    case 'memory': {
      const input = [...state.memoryInput, action.value]
      const expected = state.memorySequence[input.length - 1]
      if (action.value !== expected) {
        return { ...state, memoryInput: [], lastEvent: 'bad', status: 'Sequence broken. Try again.' }
      }
      if (input.length === state.memorySequence.length) {
        const nextDigit = ((state.memorySequence.length * 3 + state.memoryRound) % 4) + 1
        return {
          ...state,
          score: state.score + 1,
          memoryInput: [],
          memoryRound: state.memoryRound + 1,
          memorySequence: [...state.memorySequence, nextDigit],
          lastEvent: 'win',
          status: 'Sequence complete. Watch it grow.',
        }
      }
      return { ...state, memoryInput: input, lastEvent: 'good', status: `${input.length} of ${state.memorySequence.length} matched.` }
    }
    case 'rps': {
      const options = ['rock', 'paper', 'scissors']
      const computer = options[(state.score + 1) % options.length]
      const win = action.choice !== computer && ((action.choice === 'rock' && computer === 'scissors') || (action.choice === 'paper' && computer === 'rock') || (action.choice === 'scissors' && computer === 'paper'))
      return {
        ...state,
        rpsPlayer: action.choice,
        rpsComputer: computer,
        score: state.score + (win ? 1 : 0),
        lastEvent: action.choice === computer ? 'idle' : win ? 'win' : 'bad',
        status: action.choice === computer ? 'Draw. Again?' : win ? 'You win the round.' : 'The arcade wins this one.',
      }
    }
    case 'lights': {
      const next = [...state.lights]
      const row = Math.floor(action.index / 3)
      const col = action.index % 3
      for (const [r, c] of [[row, col], [row - 1, col], [row + 1, col], [row, col - 1], [row, col + 1]]) {
        if (r >= 0 && r < 3 && c >= 0 && c < 3) next[r * 3 + c] = !next[r * 3 + c]
      }
      const won = next.every((light) => !light)
      return { ...state, lights: next, score: state.score + (won ? 1 : 0), lastEvent: won ? 'win' : 'good', status: won ? 'All dark. You solved it.' : 'The board shifts with you.' }
    }
    case 'sequence': {
      const round = sequenceRounds[state.sequenceRound % sequenceRounds.length]
      const correct = action.choice === round.answer
      return {
        ...state,
        score: state.score + (correct ? 1 : 0),
        sequenceRound: state.sequenceRound + 1,
        lastEvent: correct ? 'good' : 'bad',
        status: correct ? 'Pattern confirmed.' : `Not this time. It was ${round.answer}.`,
      }
    }
    case 'nim': {
      if (state.nimOver || action.take > state.nimStones) return state
      const afterPlayer = state.nimStones - action.take
      if (afterPlayer === 0) {
        return {
          ...state,
          nimStones: 0,
          nimOver: true,
          nimWinner: 'player',
          score: state.score + 1,
          lastEvent: 'win',
          status: 'You took the last stone — victory.',
        }
      }
      const arcadeTake = afterPlayer <= 3 ? afterPlayer : afterPlayer % 4 === 0 ? 1 : afterPlayer % 4
      const leftSafe = afterPlayer % 4 === 0
      const afterArcade = afterPlayer - arcadeTake
      if (afterArcade === 0) {
        return {
          ...state,
          nimStones: 0,
          nimOver: true,
          nimWinner: 'arcade',
          lastEvent: 'bad',
          status: `Arcade took ${arcadeTake} — leave multiples of 4 next run.`,
        }
      }
      return {
        ...state,
        nimStones: afterArcade,
        lastEvent: leftSafe ? 'good' : 'idle',
        status: `You took ${action.take} · arcade took ${arcadeTake}. ${leftSafe ? 'Smart — you left a multiple of 4.' : 'Try leaving 4 or 8.'}`,
      }
    }
    case 'cipherDigit': {
      if (state.cipherOver || state.cipherDraft.length >= 3 || !/^[1-4]$/.test(action.digit)) return state
      const draft = state.cipherDraft + action.digit
      return { ...state, cipherDraft: draft, lastEvent: 'idle', status: draft.length === 3 ? 'Code staged. Press Submit.' : `Staged ${draft.length}/3 digits.` }
    }
    case 'cipherBackspace': {
      if (state.cipherOver || !state.cipherDraft.length) return state
      return { ...state, cipherDraft: state.cipherDraft.slice(0, -1), lastEvent: 'idle', status: 'Digit cleared.' }
    }
    case 'cipherSubmit': {
      if (state.cipherOver || state.cipherDraft.length !== 3) return state
      const { exact, misplaced } = evaluateCipherClues(state.cipherSecret, state.cipherDraft)
      const entry: CipherGuess = { guess: state.cipherDraft, exact, misplaced }
      const history = [...state.cipherHistory, entry]
      if (exact === 3) {
        return {
          ...state,
          cipherDraft: '',
          cipherHistory: history,
          cipherWon: true,
          cipherOver: true,
          score: state.score + Math.max(1, 7 - history.length),
          lastEvent: 'win',
          status: `Vault cracked (${state.cipherSecret}) in ${history.length} tries.`,
        }
      }
      if (history.length >= 6) {
        return {
          ...state,
          cipherDraft: '',
          cipherHistory: history,
          cipherOver: true,
          lastEvent: 'bad',
          status: `Vault sealed — code was ${state.cipherSecret}.`,
        }
      }
      return {
        ...state,
        cipherDraft: '',
        cipherHistory: history,
        lastEvent: 'good',
        status: `${entry.guess}: ${exact}● exact · ${misplaced}◐ misplaced.`,
      }
    }
  }
}

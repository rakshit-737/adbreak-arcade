import { useEffect, useReducer, useRef, useState, type Dispatch } from 'react'
import { arcadeReducer, createArcadeState, mathRounds, sequenceRounds, type ArcadeAction, type ArcadeGameId } from '../arcadeGames'
import { playTone } from '../audio'
import { readProfile, recordBrowserMove, subscribeProfile } from '../profileStore'
import { Icon } from './Icon'

type LabGame = { id: ArcadeGameId; title: string; family: string; signal: string; tone: string }
export const labGames: LabGame[] = [
  { id: 'tap', title: 'Tap Counter', family: 'Pulse', signal: 'COMBO SPRINT', tone: 'pulse' },
  { id: 'math', title: 'Quick Math', family: 'Logic', signal: 'FOUR ANSWERS', tone: 'logic' },
  { id: 'tic-tac-toe', title: 'Tic-Tac-Toe', family: 'Board', signal: '3 × 3 BOARD', tone: 'board' },
  { id: 'higher', title: 'Higher / Lower', family: 'Logic', signal: 'RANGE CUT', tone: 'logic' },
  { id: 'memory', title: 'Memory Challenge', family: 'Focus', signal: 'FLASH SEQUENCE', tone: 'focus' },
  { id: 'rps', title: 'Rock Paper Scissors', family: 'Pulse', signal: 'THREE MOVES', tone: 'pulse' },
  { id: 'lights-out', title: 'Lights Out Mini', family: 'Board', signal: '3 × 3 GRID', tone: 'board' },
  { id: 'sequence', title: 'Number Sequence', family: 'Logic', signal: 'PATTERN', tone: 'logic' },
  { id: 'nim', title: 'Nim', family: 'Code', signal: '13 STONES', tone: 'code' },
  { id: 'cipher', title: 'Cipher Vault', family: 'Code', signal: 'CODE BREAK', tone: 'code' },
]

const rpsGlyph: Record<string, string> = { rock: '🪨', paper: '📄', scissors: '✂️' }

export function ArcadeLab({ requestedGame }: { requestedGame?: ArcadeGameId | null }) {
  const [game, setGame] = useState<ArcadeGameId>('tap')
  const [state, dispatch] = useReducer(arcadeReducer, game, (id) => createArcadeState(id, 0))
  const [scorePop, setScorePop] = useState(false)
  const [bestScore, setBestScore] = useState<number>(() => readProfile().bestScores['Tap Counter'] ?? 0)
  const [memoryFlashIndex, setMemoryFlashIndex] = useState<number | null>(null)
  const [memoryShowing, setMemoryShowing] = useState(false)
  const flashTimers = useRef<number[]>([])
  const selected = labGames.find((item) => item.id === game) ?? labGames[0]

  useEffect(() => {
    if (requestedGame && requestedGame !== game) {
      setGame(requestedGame)
      dispatch({ type: 'reset', id: requestedGame })
    }
  }, [requestedGame, game])

  useEffect(() => {
    const sync = () => setBestScore(readProfile().bestScores[selected.title] ?? 0)
    sync()
    return subscribeProfile(sync)
  }, [selected.title])

  const clearFlash = () => {
    flashTimers.current.forEach((t) => window.clearTimeout(t))
    flashTimers.current = []
    setMemoryFlashIndex(null)
    setMemoryShowing(false)
  }

  const triggerMemoryPlayback = (sequence: number[]) => {
    clearFlash()
    if (window.matchMedia('(prefers-reduced-motion: reduce)').matches) {
      return
    }
    setMemoryShowing(true)
    sequence.forEach((_, idx) => {
      const start = window.setTimeout(() => setMemoryFlashIndex(idx), 180 + idx * 540)
      const off = window.setTimeout(() => setMemoryFlashIndex(null), 180 + idx * 540 + 360)
      flashTimers.current.push(start, off)
    })
    const done = window.setTimeout(() => setMemoryShowing(false), 260 + sequence.length * 540)
    flashTimers.current.push(done)
  }

  useEffect(() => {
    if (state.id === 'memory' && state.memoryInput.length === 0) {
      triggerMemoryPlayback(state.memorySequence)
    }
    return () => clearFlash()
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [state.id, state.memoryRound])

  const send = (action: ArcadeAction) => {
    const next = arcadeReducer(state, action)
    dispatch(action)
    if (action.type === 'reset') {
      playTone('reset')
      return
    }
    if (next.score > state.score) {
      setScorePop(true)
      window.setTimeout(() => setScorePop(false), 280)
    }
    if (next.lastEvent === 'win') playTone('win')
    else if (next.lastEvent === 'bad') playTone('bad')
    else if (action.type === 'tap') playTone('tap', next.tapCount)
    else if (next.lastEvent === 'good') playTone('good')
    else playTone('toggle')
    const xpGain = next.lastEvent === 'win' ? 15 : next.score > state.score ? 8 : 3
    recordBrowserMove(selected.title, next.score, xpGain)
  }

  const choose = (id: ArcadeGameId) => {
    playTone('toggle')
    setGame(id)
    dispatch({ type: 'reset', id })
  }

  useEffect(() => {
    const onKeyDown = (event: KeyboardEvent) => {
      const tag = (event.target as HTMLElement | null)?.tagName
      if (tag === 'INPUT' || tag === 'TEXTAREA' || tag === 'SELECT') return
      const labSection = document.getElementById('play')
      if (!labSection) return
      const rect = labSection.getBoundingClientRect()
      if (rect.bottom < 80 || rect.top > window.innerHeight - 80) return

      if (event.key.toLowerCase() === 'r') {
        send({ type: 'reset', id: game })
      } else if (game === 'tap' && event.key === ' ') {
        event.preventDefault()
        send({ type: 'tap' })
      }
    }
    window.addEventListener('keydown', onKeyDown)
    return () => window.removeEventListener('keydown', onKeyDown)
  })

  return <section className="arcade-lab" aria-label="Playable browser arcade">
    <div className="arcade-lab__rail">
      <div>
        <span className="eyebrow">Browser cabinet / 10 live games</span>
        <h3>Pick a cabinet.</h3>
      </div>
      <div className="arcade-rail-metrics">
        <div className="arcade-score arcade-score--muted">
          <span>BEST</span>
          <strong>{String(bestScore).padStart(2, '0')}</strong>
        </div>
        <div className={`arcade-score ${scorePop ? 'is-popping' : ''}`}>
          <span>RUN SCORE</span>
          <strong>{String(state.score).padStart(2, '0')}</strong>
        </div>
      </div>
    </div>
    <div className="arcade-lab__body">
      <aside className="cabinet-list" aria-label="Browser games">
        {labGames.map((item, index) => (
          <button
            key={item.id}
            type="button"
            className={game === item.id ? 'is-selected' : ''}
            aria-pressed={game === item.id}
            onClick={() => choose(item.id)}
            data-cursor="play"
          >
            <span>{String(index + 1).padStart(2, '0')}</span>
            <strong>{item.title}</strong>
            <small className={`fam-tag fam-tag--${item.tone}`}>{item.family}</small>
          </button>
        ))}
      </aside>
      <div className="cabinet-stage">
        <div className="cabinet-stage__top">
          <span><i className={`fam-dot fam-dot--${selected.tone}`} /> {selected.family} / {selected.signal}</span>
          <button type="button" onClick={() => send({ type: 'reset', id: game })} data-cursor="reset">
            <Icon name="arrow" /> New run <kbd>R</kbd>
          </button>
        </div>
        <div className={`cabinet-screen cabinet-screen--${state.lastEvent}`}>
          <GameBoard
            state={state}
            dispatch={send}
            memoryFlashIndex={memoryFlashIndex}
            memoryShowing={memoryShowing}
            onReplayMemory={() => triggerMemoryPlayback(state.memorySequence)}
          />
        </div>
        <div className="cabinet-stage__status">
          <span className={`status-dot status-dot--${state.lastEvent}`} />
          <span>{state.status}</span>
          <span className="cabinet-stage__note">Browser simulation · saves XP &amp; bests locally</span>
        </div>
      </div>
    </div>
  </section>
}

function GameBoard({
  state,
  dispatch,
  memoryFlashIndex,
  memoryShowing,
  onReplayMemory,
}: {
  state: ReturnType<typeof createArcadeState>
  dispatch: Dispatch<ArcadeAction>
  memoryFlashIndex: number | null
  memoryShowing: boolean
  onReplayMemory: () => void
}) {
  switch (state.id) {
    case 'tap': {
      const mult = 1 + Math.min(3, Math.floor(state.tapCount / 5))
      const tierFill = state.tapCount % 5
      return <div className="game-board game-board--tap">
        <div className="game-board__eyebrow">TAP COUNTER · COMBO ×{mult}</div>
        <strong className="tap-count">{state.tapCount}</strong>
        <div className="tier-pips" aria-hidden="true">
          {[0, 1, 2, 3, 4].map((i) => <span key={i} className={i < tierFill ? 'is-lit' : ''} />)}
        </div>
        <button type="button" className="cabinet-action cabinet-action--large" onClick={() => dispatch({ type: 'tap' })} data-cursor="tap">
          TAP <small>+{mult} SCORE · SPACE</small>
        </button>
      </div>
    }
    case 'math': {
      const round = mathRounds[state.mathRound % mathRounds.length]
      return <div className="game-board">
        <div className="game-board__eyebrow">QUICK MATH / ROUND {(state.mathRound % mathRounds.length) + 1}</div>
        <strong className="prompt">{round.prompt}</strong>
        <div className="choice-grid">
          {round.choices.map((choice) => (
            <button type="button" className="cabinet-action" key={choice} onClick={() => dispatch({ type: 'math', choice })}>{choice}</button>
          ))}
        </div>
      </div>
    }
    case 'tic-tac-toe':
      return <div className="game-board">
        <div className="game-board__eyebrow">TIC-TAC-TOE / YOU ARE X</div>
        <div className="tic-board">
          {state.board.map((cell, index) => {
            const isWin = state.winningLine?.includes(index) ?? false
            return <button
              type="button"
              key={index}
              className={`tic-cell ${isWin ? 'is-winning' : ''} ${cell === 'O' ? 'is-o' : ''}`}
              disabled={Boolean(cell) || Boolean(state.winner)}
              onClick={() => dispatch({ type: 'tic', index })}
            >
              {cell ?? ''}
            </button>
          })}
        </div>
        <p className="game-board__hint">{state.winner ? 'Start a new run to play again.' : 'Place an X. The arcade answers with O.'}</p>
      </div>
    case 'higher':
      return <div className="game-board">
        <div className="game-board__eyebrow">HIGHER / LOWER / FIND THE SIGNAL</div>
        <strong className="prompt">{state.low} — {state.high}</strong>
        <div className="choice-grid choice-grid--three">
          {[state.low, Math.floor((state.low + state.high) / 2), state.high]
            .filter((value, index, values) => values.indexOf(value) === index)
            .map((guess) => (
              <button type="button" className="cabinet-action" key={guess} onClick={() => dispatch({ type: 'higher', guess })}>{guess}</button>
            ))}
        </div>
      </div>
    case 'memory': {
      const activeDigit = memoryFlashIndex !== null ? state.memorySequence[memoryFlashIndex] : null
      return <div className="game-board">
        <div className="game-board__eyebrow">MEMORY / ROUND {state.memoryRound} · {memoryShowing ? 'WATCH' : 'REPEAT'}</div>
        <div className="memory-slots" aria-label="Memory sequence progress">
          {state.memorySequence.map((value, index) => {
            const revealed = index < state.memoryInput.length
            const flashing = memoryFlashIndex === index
            return <span key={index} className={`memory-slot ${revealed ? 'is-matched' : ''} ${flashing ? 'is-flash' : ''}`}>
              {revealed || flashing ? value : '·'}
            </span>
          })}
        </div>
        <div className="choice-grid">
          {[1, 2, 3, 4].map((value) => (
            <button
              type="button"
              className={`cabinet-action ${activeDigit === value ? 'is-flash' : ''}`}
              key={value}
              onClick={() => dispatch({ type: 'memory', value })}
            >
              {value}
            </button>
          ))}
        </div>
        <button type="button" className="cabinet-link" onClick={onReplayMemory}>↻ Replay flash clue</button>
      </div>
    }
    case 'rps':
      return <div className="game-board">
        <div className="game-board__eyebrow">ROCK / PAPER / SCISSORS</div>
        <strong className="prompt prompt--rps">
          {state.rpsPlayer ? `${rpsGlyph[state.rpsPlayer]} vs ${rpsGlyph[state.rpsComputer ?? '']}` : 'Choose your move.'}
        </strong>
        <div className="choice-grid choice-grid--three">
          {['rock', 'paper', 'scissors'].map((choice) => (
            <button type="button" className="cabinet-action" key={choice} onClick={() => dispatch({ type: 'rps', choice })}>
              <span className="btn-glyph">{rpsGlyph[choice]}</span> {choice}
            </button>
          ))}
        </div>
      </div>
    case 'lights-out':
      return <div className="game-board">
        <div className="game-board__eyebrow">LIGHTS OUT / MAKE IT DARK</div>
        <div className="lights-board">
          {state.lights.map((light, index) => (
            <button
              type="button"
              key={index}
              className={`light-cell ${light ? 'is-on' : ''}`}
              aria-label={`Light ${index + 1} ${light ? 'on' : 'off'}`}
              onClick={() => dispatch({ type: 'lights', index })}
            />
          ))}
        </div>
        <p className="game-board__hint">Tap a cell to flip it and its orthogonal neighbours.</p>
      </div>
    case 'sequence': {
      const round = sequenceRounds[state.sequenceRound % sequenceRounds.length]
      return <div className="game-board">
        <div className="game-board__eyebrow">NUMBER SEQUENCE / WHAT NEXT?</div>
        <strong className="prompt prompt--sequence">{round.shown.join('  ')}  ▢</strong>
        <div className="choice-grid">
          {round.choices.map((choice) => (
            <button type="button" className="cabinet-action" key={choice} onClick={() => dispatch({ type: 'sequence', choice })}>{choice}</button>
          ))}
        </div>
      </div>
    }
    case 'nim': {
      const groups: number[][] = []
      for (let i = 0; i < state.nimStones; i += 4) {
        groups.push(Array.from({ length: Math.min(4, state.nimStones - i) }))
      }
      return <div className="game-board">
        <div className="game-board__eyebrow">NIM / {state.nimStones} STONES LEFT · TAKE LAST TO WIN</div>
        <div className="nim-tray" aria-label={`${state.nimStones} stones remaining`}>
          {state.nimStones === 0 ? <span className="nim-empty">All stones cleared</span> : groups.map((group, gi) => (
            <div className="nim-group" key={gi}>
              {group.map((_, si) => <span className="nim-stone" key={si} />)}
            </div>
          ))}
        </div>
        <div className="choice-grid choice-grid--three">
          {([1, 2, 3] as const).map((take) => (
            <button
              type="button"
              className="cabinet-action"
              key={take}
              disabled={state.nimOver || take > state.nimStones}
              onClick={() => dispatch({ type: 'nim', take })}
            >
              TAKE {take}
            </button>
          ))}
        </div>
        <p className="game-board__hint">Strategy: leave multiples of 4 (4, 8, 12).</p>
      </div>
    }
    case 'cipher':
      return <div className="game-board">
        <div className="game-board__eyebrow">CIPHER VAULT / 3 DIGITS (1–4) · {6 - state.cipherHistory.length} TRIES LEFT</div>
        <div className="cipher-draft" aria-label="Current cipher draft">
          {[0, 1, 2].map((i) => <span key={i} className={state.cipherDraft[i] ? 'is-filled' : ''}>{state.cipherDraft[i] ?? '·'}</span>)}
        </div>
        <div className="choice-grid">
          {['1', '2', '3', '4'].map((digit) => (
            <button
              type="button"
              className="cabinet-action"
              key={digit}
              disabled={state.cipherOver || state.cipherDraft.length >= 3}
              onClick={() => dispatch({ type: 'cipherDigit', digit })}
            >
              {digit}
            </button>
          ))}
        </div>
        <div className="cipher-controls">
          <button type="button" className="cabinet-action" disabled={state.cipherOver || !state.cipherDraft.length} onClick={() => dispatch({ type: 'cipherBackspace' })}>⌫ CLEAR</button>
          <button type="button" className="cabinet-action cabinet-action--accent" disabled={state.cipherOver || state.cipherDraft.length !== 3} onClick={() => dispatch({ type: 'cipherSubmit' })}>SUBMIT</button>
        </div>
        {state.cipherHistory.length > 0 && <div className="cipher-log">
          {state.cipherHistory.map((item, idx) => (
            <span key={idx}><b>{item.guess}</b> {item.exact}● {item.misplaced}◐</span>
          ))}
        </div>}
      </div>
  }
}

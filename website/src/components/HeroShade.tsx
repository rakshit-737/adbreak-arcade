import { useEffect, useState } from 'react'
import { playTone } from '../audio'
import { Icon } from './Icon'

export function HeroShade() {
  const [expanded, setExpanded] = useState(true)
  const [score, setScore] = useState(8)
  const [pulse, setPulse] = useState(false)
  const [arrived, setArrived] = useState(() => window.matchMedia('(prefers-reduced-motion: reduce)').matches)

  useEffect(() => {
    const enter = window.setTimeout(() => setArrived(true), 100)
    const tick = window.setInterval(() => {
      setScore((value) => (value >= 14 ? 8 : value + 1))
    }, 3400)
    return () => {
      window.clearTimeout(enter)
      window.clearInterval(tick)
    }
  }, [])

  const handleTap = () => {
    playTone('tap', score)
    setScore((value) => value + 1)
    setPulse(true)
    window.setTimeout(() => setPulse(false), 240)
  }

  return <div className={`hero-shade ${arrived ? 'is-arrived' : ''}`} aria-label="Conceptual Android notification shade visualization">
    <div className="hero-shade__status"><span>9:41</span><span>▮▮▮ ◇ 100%</span></div>
    <div className="hero-shade__quick"><span>Wi-Fi</span><span>Quiet</span><span>Auto</span><span>⌁</span></div>
    <div className="hero-shade__rule" />
    <div className="hero-notification hero-notification--other">
      <span className="hero-notification__icon">N</span>
      <div><b>Now playing</b><small>Something else can stay in front.</small></div>
      <time>now</time>
    </div>
    <div className={`hero-notification hero-notification--arcade ${expanded ? 'is-expanded' : ''}`}>
      <div className="hero-notification__head">
        <span className="hero-notification__icon hero-notification__icon--arcade">
          <svg viewBox="0 0 24 24" width="18" height="18" aria-hidden="true" fill="currentColor">
            <path d="M7 6h3v4h1.2V6h1.6v4H14V6h3a5 5 0 0 1 0 10H7A5 5 0 0 1 7 6zm-.8 3.2v2h-2v1.6h2v2h1.6v-2h2v-1.6h-2v-2zm10.6 1.2a1.2 1.2 0 1 0 0 2.4 1.2 1.2 0 0 0 0-2.4zm-2.4 2.4a1.2 1.2 0 1 0 0 2.4 1.2 1.2 0 0 0 0-2.4z" />
          </svg>
        </span>
        <div><b>AdBreak Arcade</b><small>Tap Counter · quiet channel</small></div>
        <span className="hero-badge"><i /> LIVE</span>
      </div>
      <div className="hero-notification__content">
        <div className="hero-notification__meta">
          <span>ROUND 04 / TARGET SPRINT</span>
          <strong className={pulse ? 'is-popping' : ''}>{String(score).padStart(2, '0')} SCORE</strong>
        </div>
        <h3>Keep the streak alive.</h3>
        <div className="hero-notification__meter">
          <span style={{ width: `${Math.min(100, (score / 20) * 100)}%` }} />
        </div>
        {expanded && <div className="hero-notification__actions">
          <button type="button" onClick={handleTap}>TAP +{1 + Math.min(3, Math.floor(score / 5))}</button>
          <button type="button" onClick={() => { playTone('reset'); setScore(8) }}>RESET</button>
          <button type="button" onClick={() => { playTone('toggle'); setExpanded(false) }}>FOLD</button>
        </div>}
      </div>
      <button
        className="hero-notification__expand"
        type="button"
        onClick={() => { playTone('toggle'); setExpanded((value) => !value) }}
        aria-expanded={expanded}
      >
        {expanded ? 'Collapse notification' : 'Expand notification'} <Icon name="chevron" />
      </button>
    </div>
    <p className="hero-shade__caption"><span>CONCEPTUAL ANDROID UI</span> Outer shell and device presentation belong to Android System UI.</p>
  </div>
}

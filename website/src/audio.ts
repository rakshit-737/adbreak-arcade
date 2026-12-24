type SoundKind = 'tap' | 'good' | 'bad' | 'win' | 'toggle' | 'reset'

let ctx: AudioContext | null = null
const STORAGE_KEY = 'adbreak-sound'

export function isSoundEnabled(): boolean {
  if (typeof window === 'undefined') return false
  try {
    return window.localStorage.getItem(STORAGE_KEY) !== 'off'
  } catch {
    return true
  }
}

export function setSoundEnabled(enabled: boolean): void {
  if (typeof window === 'undefined') return
  try {
    window.localStorage.setItem(STORAGE_KEY, enabled ? 'on' : 'off')
  } catch {
    // Ignore storage errors in private browsing modes.
  }
}

function getContext(): AudioContext | null {
  if (typeof window === 'undefined') return null
  const Ctor = window.AudioContext || (window as unknown as { webkitAudioContext?: typeof AudioContext }).webkitAudioContext
  if (!Ctor) return null
  if (!ctx) ctx = new Ctor()
  if (ctx.state === 'suspended') {
    void ctx.resume().catch(() => undefined)
  }
  return ctx
}

export function playTone(kind: SoundKind, pitchBoost = 0): void {
  if (!isSoundEnabled()) return
  const audio = getContext()
  if (!audio) return
  const now = audio.currentTime

  const playNote = (freq: number, start: number, duration: number, type: OscillatorType, gainPeak: number) => {
    const osc = audio.createOscillator()
    const gain = audio.createGain()
    osc.type = type
    osc.frequency.setValueAtTime(freq, start)
    gain.gain.setValueAtTime(0.0001, start)
    gain.gain.exponentialRampToValueAtTime(gainPeak, start + 0.008)
    gain.gain.exponentialRampToValueAtTime(0.0001, start + duration)
    osc.connect(gain)
    gain.connect(audio.destination)
    osc.start(start)
    osc.stop(start + duration + 0.01)
  }

  switch (kind) {
    case 'tap':
      playNote(260 + Math.min(pitchBoost, 10) * 28, now, 0.06, 'triangle', 0.055)
      break
    case 'toggle':
      playNote(380, now, 0.045, 'sine', 0.04)
      break
    case 'good':
      playNote(523.25, now, 0.09, 'triangle', 0.05)
      playNote(659.25, now + 0.055, 0.12, 'triangle', 0.05)
      break
    case 'bad':
      playNote(196, now, 0.11, 'sawtooth', 0.03)
      playNote(155.56, now + 0.06, 0.13, 'sawtooth', 0.025)
      break
    case 'win':
      playNote(523.25, now, 0.11, 'triangle', 0.055)
      playNote(659.25, now + 0.08, 0.11, 'triangle', 0.055)
      playNote(783.99, now + 0.16, 0.22, 'triangle', 0.06)
      break
    case 'reset':
      playNote(320, now, 0.05, 'sine', 0.035)
      playNote(240, now + 0.045, 0.07, 'sine', 0.03)
      break
  }
}

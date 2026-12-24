import { useEffect, useState } from 'react'
import { playTone } from '../audio'
import { clearBrowserProfile, readProfile, subscribeProfile, type BrowserProfile } from '../profileStore'

export function ProfileCard() {
  const [profile, setProfile] = useState<BrowserProfile>(() => readProfile())

  useEffect(() => subscribeProfile(() => setProfile(readProfile())), [])

  const level = Math.floor(profile.xp / 100) + 1
  const xpInto = profile.xp % 100
  const bestEntry = Object.entries(profile.bestScores).sort((a, b) => b[1] - a[1])[0]

  return <div className="progress-card">
    <div className="progress-card__top">
      <span>BROWSER LEVEL</span>
      <strong>{String(level).padStart(2, '0')}</strong>
      <span>{profile.moves > 0 ? 'LIVE / LOCALSTORAGE' : 'PLAY TO LEVEL UP'}</span>
    </div>
    <div className="xp-track"><span style={{ width: `${xpInto}%` }} /></div>
    <div className="progress-card__meta">
      <span>{profile.xp} XP</span>
      <span>{100 - xpInto} TO LEVEL {String(level + 1).padStart(2, '0')}</span>
    </div>
    <div className="progress-card__rows">
      <div><span>RECENT</span><strong>{profile.recent.length ? profile.recent.slice(0, 2).join(' · ') : 'Play a cabinet above'}</strong></div>
      <div><span>TOP SCORE</span><strong>{bestEntry ? `${bestEntry[0]} · ${bestEntry[1]}` : 'No run recorded yet'}</strong></div>
      <div><span>FAVOURITES</span><strong>{String(profile.favorites.length).padStart(2, '0')} saved locally</strong></div>
    </div>
    {(profile.xp > 0 || profile.favorites.length > 0) && (
      <button
        type="button"
        className="profile-reset"
        onClick={() => { playTone('reset'); clearBrowserProfile() }}
      >
        Clear local browser profile
      </button>
    )}
  </div>
}

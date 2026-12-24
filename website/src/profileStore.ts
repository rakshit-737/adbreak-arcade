export type BrowserProfile = {
  xp: number
  moves: number
  bestScores: Record<string, number>
  recent: string[]
  favorites: string[]
}

const PROFILE_KEY = 'adbreak-browser-profile-v2'
const LISTENERS = new Set<() => void>()

const defaultProfile: BrowserProfile = {
  xp: 0,
  moves: 0,
  bestScores: {},
  recent: [],
  favorites: [],
}

export function readProfile(): BrowserProfile {
  if (typeof window === 'undefined') return { ...defaultProfile, bestScores: {}, recent: [], favorites: [] }
  try {
    const raw = window.localStorage.getItem(PROFILE_KEY)
    if (!raw) return { ...defaultProfile, bestScores: {}, recent: [], favorites: [] }
    const parsed = JSON.parse(raw) as Partial<BrowserProfile>
    return {
      xp: typeof parsed.xp === 'number' && parsed.xp >= 0 ? parsed.xp : 0,
      moves: typeof parsed.moves === 'number' && parsed.moves >= 0 ? parsed.moves : 0,
      bestScores: parsed.bestScores && typeof parsed.bestScores === 'object' ? parsed.bestScores : {},
      recent: Array.isArray(parsed.recent) ? parsed.recent.filter((v): v is string => typeof v === 'string').slice(0, 5) : [],
      favorites: Array.isArray(parsed.favorites) ? parsed.favorites.filter((v): v is string => typeof v === 'string') : [],
    }
  } catch {
    return { ...defaultProfile, bestScores: {}, recent: [], favorites: [] }
  }
}

function writeProfile(next: BrowserProfile): void {
  if (typeof window === 'undefined') return
  try {
    window.localStorage.setItem(PROFILE_KEY, JSON.stringify(next))
  } catch {
    // Ignore quota/storage errors.
  }
  LISTENERS.forEach((fn) => fn())
}

export function subscribeProfile(listener: () => void): () => void {
  LISTENERS.add(listener)
  return () => LISTENERS.delete(listener)
}

export function recordBrowserMove(gameLabel: string, score: number, xpGain = 5): void {
  const current = readProfile()
  const prevBest = current.bestScores[gameLabel] ?? 0
  const nextBest = score > prevBest ? { ...current.bestScores, [gameLabel]: score } : current.bestScores
  const nextRecent = [gameLabel, ...current.recent.filter((item) => item !== gameLabel)].slice(0, 4)
  writeProfile({
    ...current,
    xp: current.xp + xpGain,
    moves: current.moves + 1,
    bestScores: nextBest,
    recent: nextRecent,
  })
}

export function toggleFavoriteId(gameId: string): string[] {
  const current = readProfile()
  const favorites = current.favorites.includes(gameId)
    ? current.favorites.filter((id) => id !== gameId)
    : [...current.favorites, gameId]
  writeProfile({ ...current, favorites })
  return favorites
}

export function clearBrowserProfile(): void {
  writeProfile({ xp: 0, moves: 0, bestScores: {}, recent: [], favorites: [] })
}

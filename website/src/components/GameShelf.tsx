import { useEffect, useMemo, useState } from 'react'
import { type ArcadeGameId } from '../arcadeGames'
import { playTone } from '../audio'
import { games, type Game, type GameCategory } from '../content'
import { readProfile, subscribeProfile, toggleFavoriteId } from '../profileStore'
import { Icon, type IconName } from './Icon'

const categories: Array<'All' | GameCategory> = ['All', 'Action', 'Logic', 'Words & knowledge', 'Board']
const familyFor = (game: Game) =>
  game.category === 'Action' ? 'Pulse' : game.category === 'Board' ? 'Board' : game.category === 'Words & knowledge' ? 'Words' : 'Logic'
const toneFor = (game: Game) =>
  game.id === 'cipher_vault' || game.id === 'mastermind_mini' || game.id === 'nim' || game.id === 'cyber_heist'
    ? 'code'
    : game.category === 'Action'
      ? 'pulse'
      : game.category === 'Board'
        ? 'board'
        : game.category === 'Words & knowledge'
          ? 'words'
          : 'logic'

const browserCabinetMap: Record<string, ArcadeGameId> = {
  tap_counter: 'tap',
  quick_math: 'math',
  tic_tac_toe: 'tic-tac-toe',
  higher_lower: 'higher',
  memory_challenge: 'memory',
  rock_paper_scissors: 'rps',
  lights_out_mini: 'lights-out',
  number_sequence: 'sequence',
  nim: 'nim',
  cipher_vault: 'cipher',
}

export function GameShelf({ onJumpToCabinet }: { onJumpToCabinet?: (id: ArcadeGameId) => void }) {
  const [category, setCategory] = useState<'All' | GameCategory>('All')
  const [query, setQuery] = useState('')
  const [selected, setSelected] = useState<Game | null>(null)
  const [favorites, setFavorites] = useState<string[]>(() => readProfile().favorites)

  useEffect(() => subscribeProfile(() => setFavorites(readProfile().favorites)), [])

  const visibleGames = useMemo(() => games.filter((game) => {
    const matchesCategory = category === 'All' || game.category === category
    return matchesCategory && `${game.title} ${game.description} ${game.signal} ${familyFor(game)}`.toLowerCase().includes(query.toLowerCase().trim())
  }), [category, query])

  useEffect(() => {
    if (!selected) return
    const close = (event: KeyboardEvent) => { if (event.key === 'Escape') setSelected(null) }
    window.addEventListener('keydown', close)
    return () => window.removeEventListener('keydown', close)
  }, [selected])

  const toggleFavorite = (id: string) => {
    playTone('toggle')
    setFavorites(toggleFavoriteId(id))
  }

  return <div className="shelf-wrap">
    <div className="catalogue-banner-card">
      <img src={`${import.meta.env.BASE_URL}banners/catalogue-banner.webp`} alt="Minimalist hardware cartridges representing the six game families" loading="lazy" />
      <div className="catalogue-banner-scrim">
        <div>
          <span className="eyebrow">Hardware-inspired shelf</span>
          <strong>25 offline cartridges · 6 families</strong>
        </div>
        <div className="family-legend" aria-label="Game families">
          <span className="fam-chip"><i className="fam-dot fam-dot--pulse" /> Pulse</span>
          <span className="fam-chip"><i className="fam-dot fam-dot--logic" /> Logic</span>
          <span className="fam-chip"><i className="fam-dot fam-dot--words" /> Words</span>
          <span className="fam-chip"><i className="fam-dot fam-dot--board" /> Board</span>
          <span className="fam-chip"><i className="fam-dot fam-dot--code" /> Code</span>
          <span className="fam-chip"><i className="fam-dot fam-dot--focus" /> Focus</span>
        </div>
      </div>
    </div>

    <div className="shelf-tools">
      <div className="filter-pills" aria-label="Filter game catalogue">
        {categories.map((item) => (
          <button
            key={item}
            type="button"
            className={category === item ? 'is-active' : ''}
            aria-pressed={category === item}
            onClick={() => { playTone('toggle'); setCategory(item) }}
          >
            {item}
          </button>
        ))}
      </div>
      <label className="search-field">
        <Icon name="search" />
        <span className="sr-only">Search games</span>
        <input value={query} onChange={(event) => setQuery(event.target.value)} placeholder="Search by name or mechanic" />
      </label>
    </div>

    <div className="shelf-count" aria-live="polite">
      <strong>{visibleGames.length}</strong> visible / {games.length} registered <span>· {favorites.length} saved locally</span>
    </div>

    <div className="game-shelf" aria-live="polite">
      {visibleGames.map((game, index) => (
        <GameTile
          key={game.id}
          {...game}
          index={index}
          favorite={favorites.includes(game.id)}
          playable={Boolean(browserCabinetMap[game.id])}
          onPreview={() => { playTone('toggle'); setSelected(game) }}
          onFavorite={() => toggleFavorite(game.id)}
        />
      ))}
    </div>

    {visibleGames.length === 0 && (
      <div className="empty-state">
        <Icon name="search" />
        <strong>No game matches that search.</strong>
        <button type="button" onClick={() => { setQuery(''); setCategory('All') }}>Clear filters</button>
      </div>
    )}

    <p className="shelf-note">
      <span className="eyebrow">Inventory</span> Sourced from the 25 factories registered in <code>GameRegistry</code>. Select any tile for details or jump into playable cabinets.
    </p>

    {selected && (
      <GamePreview
        game={selected}
        favorite={favorites.includes(selected.id)}
        cabinetId={browserCabinetMap[selected.id]}
        onClose={() => setSelected(null)}
        onFavorite={() => toggleFavorite(selected.id)}
        onPlayCabinet={(cabId) => {
          setSelected(null)
          onJumpToCabinet?.(cabId)
          document.getElementById('play')?.scrollIntoView({ behavior: 'smooth' })
        }}
      />
    )}
  </div>
}

type GameTileProps = Game & {
  index: number
  favorite: boolean
  playable: boolean
  onPreview: () => void
  onFavorite: () => void
}

function GameTile({ id, title, category, description, signal, icon, index, favorite, playable, onPreview, onFavorite }: GameTileProps) {
  const tone = toneFor({ id, title, category, description, signal, icon })
  return <article className={`game-tile game-tile--${index % 4}`}>
    <button className="game-tile__open" type="button" onClick={onPreview} data-cursor="preview">
      <span className="game-tile__topline">
        <span className="game-tile__number">{String(index + 1).padStart(2, '0')}</span>
        <span className={`game-tile__icon fam-border--${tone}`}><Icon name={icon as IconName} /></span>
        <span className="game-tile__signal">{signal}</span>
      </span>
      <span className="game-tile__body">
        <span className="game-tile__category"><i className={`fam-dot fam-dot--${tone}`} /> {category} / {playable ? 'TRY LIVE' : 'ANDROID'}</span>
        <strong>{title}</strong>
        <span>{description}</span>
      </span>
      <span className="game-tile__footer">
        <span>{playable ? 'CABINET READY' : 'OFFLINE / READY'}</span>
        <span>VIEW ↗</span>
      </span>
    </button>
    <button
      className={`game-tile__favorite ${favorite ? 'is-favorite' : ''}`}
      type="button"
      aria-label={`${favorite ? 'Remove' : 'Add'} ${title} ${favorite ? 'from' : 'to'} local favourites`}
      onClick={onFavorite}
    >
      {favorite ? '★' : '☆'}
    </button>
  </article>
}

function GamePreview({
  game,
  favorite,
  cabinetId,
  onClose,
  onFavorite,
  onPlayCabinet,
}: {
  game: Game
  favorite: boolean
  cabinetId?: ArcadeGameId
  onClose: () => void
  onFavorite: () => void
  onPlayCabinet: (id: ArcadeGameId) => void
}) {
  return <div className="preview-backdrop" role="presentation" onMouseDown={(event) => { if (event.target === event.currentTarget) onClose() }}>
    <section className="game-preview" role="dialog" aria-modal="true" aria-labelledby="game-preview-title">
      <button className="preview-close" type="button" onClick={onClose} aria-label="Close game preview"><Icon name="x" /></button>
      <div className="preview-art">
        <span className="preview-art__grid" />
        <span className="preview-art__glyph">{game.icon === 'plus' ? '+' : game.icon === 'board' ? '▦' : game.icon === 'lock' ? '◇' : '◌'}</span>
        <span className="preview-art__label">{game.signal}</span>
      </div>
      <div className="preview-copy">
        <p className="eyebrow">{game.category} / {familyFor(game)} family</p>
        <h2 id="game-preview-title">{game.title}</h2>
        <p>{game.description}</p>
        <div className="preview-meta"><span>OBJECTIVE</span><strong>{game.signal}</strong></div>
        <div className="preview-meta"><span>INPUT</span><strong>NOTIFICATION BUTTONS</strong></div>
        <div className="preview-meta"><span>BROWSER DEMO</span><strong>{cabinetId ? 'AVAILABLE ABOVE' : 'ANDROID ONLY'}</strong></div>
        <div className="preview-actions">
          {cabinetId && (
            <button className="button button--primary" type="button" onClick={() => onPlayCabinet(cabinetId)}>
              Play cabinet <Icon name="arrow" />
            </button>
          )}
          <button className={`preview-favorite ${favorite ? 'is-favorite' : ''}`} type="button" onClick={onFavorite}>
            {favorite ? '★ Saved locally' : '☆ Save locally'}
          </button>
        </div>
      </div>
    </section>
  </div>
}

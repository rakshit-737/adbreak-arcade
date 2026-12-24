package com.adbreak.arcade.ui

import android.Manifest
import android.animation.ValueAnimator
import android.content.pm.PackageManager
import android.content.res.ColorStateList
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.text.Editable
import android.text.TextWatcher
import android.view.Gravity
import android.view.HapticFeedbackConstants
import android.view.MotionEvent
import android.view.View
import android.view.animation.AnimationUtils
import android.view.animation.DecelerateInterpolator
import android.widget.ArrayAdapter
import android.widget.CheckBox
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.HorizontalScrollView
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ProgressBar
import android.widget.ScrollView
import android.widget.Spinner
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import androidx.appcompat.app.AppCompatDelegate
import androidx.core.view.ViewCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import com.adbreak.arcade.BuildConfig
import com.adbreak.arcade.R
import com.adbreak.arcade.core.ArcadeGame
import com.adbreak.arcade.core.GameRegistry
import com.adbreak.arcade.data.ArcadeStore
import com.adbreak.arcade.notification.NotificationController
import com.adbreak.arcade.trigger.SelectableLaunchableApp
import com.adbreak.arcade.trigger.SmartAppTriggerService
import com.adbreak.arcade.trigger.SmartAppTriggerServiceFactory
import com.adbreak.arcade.trigger.SmartTriggerConfig
import com.adbreak.arcade.trigger.SmartTriggerPollResult
import com.adbreak.arcade.trigger.SmartTriggerSettings
import com.adbreak.arcade.ui.game.GameFamily
import com.adbreak.arcade.ui.game.GamePresentationCatalog
import com.google.android.material.button.MaterialButton
import com.google.android.material.card.MaterialCardView
import com.google.android.material.switchmaterial.SwitchMaterial
import kotlin.math.roundToInt

class MainActivity : AppCompatActivity() {
    private enum class Screen { HOME, LIBRARY, SCORES, SETTINGS, ABOUT, SMART_TRIGGERS }

    private lateinit var store: ArcadeStore
    private lateinit var content: LinearLayout
    private lateinit var scrollView: ScrollView
    private lateinit var notification: NotificationController
    private var screen = Screen.HOME
    private var pendingStartGameId: String? = null
    private val requestCode = 7302
    private val motionInterpolator = DecelerateInterpolator(1.7f)

    override fun onCreate(savedInstanceState: Bundle?) {
        val savedTheme = getSharedPreferences("arcade_state", MODE_PRIVATE).getString("theme_mode", "system")
        AppCompatDelegate.setDefaultNightMode(when (savedTheme) {
            "light" -> AppCompatDelegate.MODE_NIGHT_NO
            "dark" -> AppCompatDelegate.MODE_NIGHT_YES
            else -> AppCompatDelegate.MODE_NIGHT_FOLLOW_SYSTEM
        })
        super.onCreate(savedInstanceState)
        WindowCompat.setDecorFitsSystemWindows(window, false)
        setContentView(R.layout.activity_main)
        store = ArcadeStore(this)
        notification = NotificationController(this)
        content = findViewById(R.id.screenContainer)
        scrollView = findViewById(R.id.mainScroll)
        screen = savedInstanceState?.getString(KEY_SCREEN)?.let { runCatching { Screen.valueOf(it) }.getOrNull() } ?: Screen.HOME

        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.activityRoot)) { view, insets ->
            val bars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            view.setPadding(0, bars.top, 0, bars.bottom)
            insets
        }
        findViewById<View>(R.id.navHome).setOnClickListener { tapNav(it) { showHome() } }
        findViewById<View>(R.id.navLibrary).setOnClickListener { tapNav(it) { showLibrary() } }
        findViewById<View>(R.id.navScores).setOnClickListener { tapNav(it) { showScores() } }
        findViewById<View>(R.id.navSettings).setOnClickListener { tapNav(it) { showSettings() } }
        findViewById<View>(R.id.navAbout).setOnClickListener { tapNav(it) { showAbout() } }
        renderCurrentScreen()
    }

    override fun onResume() {
        super.onResume()
        pollSmartTrigger()
        if (::content.isInitialized) renderCurrentScreen()
    }

    override fun onSaveInstanceState(outState: Bundle) {
        outState.putString(KEY_SCREEN, screen.name)
        super.onSaveInstanceState(outState)
    }

    private fun tapNav(view: View, navigate: () -> Unit) {
        view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
        scrollView.smoothScrollTo(0, 0)
        navigate()
    }

    private fun animationsEnabled(): Boolean {
        val scale = runCatching {
            Settings.Global.getFloat(contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f)
        }.getOrDefault(1f)
        return scale > 0f
    }

    private fun animateScreenEntrance() {
        if (!animationsEnabled()) return
        val maxAnimated = minOf(content.childCount, 7)
        for (i in 0 until maxAnimated) {
            val child = content.getChildAt(i) ?: continue
            child.alpha = 0f
            child.translationY = dp(14).toFloat()
            child.animate()
                .alpha(1f)
                .translationY(0f)
                .setStartDelay((i * 36L).coerceAtMost(210L))
                .setDuration(260L)
                .setInterpolator(motionInterpolator)
                .start()
        }
    }

    private fun animateProgress(bar: ProgressBar, target: Int) {
        val clamped = target.coerceIn(0, bar.max)
        if (!animationsEnabled() || clamped == 0) {
            bar.progress = clamped
            return
        }
        ValueAnimator.ofInt(0, clamped).apply {
            duration = 460L
            interpolator = motionInterpolator
            addUpdateListener { anim -> bar.progress = anim.animatedValue as Int }
            start()
        }
    }

    private fun attachPressMotion(view: View) {
        if (!animationsEnabled()) return
        view.setOnTouchListener { v, event ->
            when (event.actionMasked) {
                MotionEvent.ACTION_DOWN -> v.animate().scaleX(0.975f).scaleY(0.975f).setDuration(90L).start()
                MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> v.animate().scaleX(1f).scaleY(1f).setDuration(140L).start()
            }
            false
        }
    }

    private fun renderCurrentScreen() {
        when (screen) {
            Screen.HOME -> showHome()
            Screen.LIBRARY -> showLibrary()
            Screen.SCORES -> showScores()
            Screen.SETTINGS -> showSettings()
            Screen.ABOUT -> showAbout()
            Screen.SMART_TRIGGERS -> showSmartTriggers()
        }
        updateNavigation()
    }

    private fun updateNavigation() {
        if (!::content.isInitialized) return
        val selected = when (screen) {
            Screen.SMART_TRIGGERS -> R.id.navSettings
            Screen.HOME -> R.id.navHome
            Screen.LIBRARY -> R.id.navLibrary
            Screen.SCORES -> R.id.navScores
            Screen.SETTINGS -> R.id.navSettings
            Screen.ABOUT -> R.id.navAbout
        }
        listOf(R.id.navHome, R.id.navLibrary, R.id.navScores, R.id.navSettings, R.id.navAbout).forEach { id ->
            findViewById<MaterialButton>(id).apply {
                isSelected = id == selected
                val colorRes = if (isSelected) R.color.arcade_orange else R.color.arcade_on_surface_variant
                setTextColor(getColor(if (isSelected) R.color.arcade_on_primary_container else R.color.arcade_on_surface_variant))
                iconTint = ColorStateList.valueOf(getColor(colorRes))
                setTypeface(null, if (isSelected) Typeface.BOLD else Typeface.NORMAL)
            }
        }
    }

    private fun heroBannerCard(): View {
        val card = MaterialCardView(this).apply {
            radius = dp(16).toFloat()
            cardElevation = dp(2).toFloat()
            strokeWidth = dp(1)
            strokeColor = getColor(R.color.arcade_banner_line)
            setCardBackgroundColor(getColor(R.color.arcade_banner_bg))
            layoutParams = LinearLayout.LayoutParams(-1, dp(196)).apply { setMargins(0, 0, 0, dp(16)) }
        }
        val frame = FrameLayout(this).apply {
            layoutParams = FrameLayout.LayoutParams(-1, -1)
        }
        frame.addView(ImageView(this).apply {
            setImageResource(R.drawable.banner_home)
            scaleType = ImageView.ScaleType.CENTER_CROP
            contentDescription = "AdBreak Arcade handheld notification banner artwork"
            layoutParams = FrameLayout.LayoutParams(-1, -1)
        })
        frame.addView(View(this).apply {
            background = GradientDrawable(
                GradientDrawable.Orientation.LEFT_RIGHT,
                intArrayOf(Color.parseColor("#E8151515"), Color.parseColor("#A8151515"), Color.parseColor("#18151515")),
            )
            layoutParams = FrameLayout.LayoutParams(-1, -1)
        })
        val overlay = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(20), dp(16), dp(20), dp(16))
            layoutParams = FrameLayout.LayoutParams(-1, -1)
        }
        val statusRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(9), dp(4), dp(10), dp(4))
            setBackgroundResource(R.drawable.bg_banner_badge)
            layoutParams = LinearLayout.LayoutParams(-2, -2).apply { bottomMargin = dp(12) }
        }
        val isLive = store.active && notification.canPost()
        val dot = View(this).apply {
            background = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                setColor(getColor(if (isLive) R.color.arcade_orange else R.color.arcade_olive))
            }
            layoutParams = LinearLayout.LayoutParams(dp(7), dp(7)).apply { marginEnd = dp(6) }
        }
        if (isLive && animationsEnabled()) {
            dot.startAnimation(AnimationUtils.loadAnimation(this, R.anim.pulse_dot))
        }
        statusRow.addView(dot)
        statusRow.addView(TextView(this).apply {
            text = if (isLive) "LIVE IN SHADE" else "ADBREAK · V${BuildConfig.VERSION_NAME}"
            textSize = 10f
            letterSpacing = 0.08f
            setTextColor(getColor(R.color.arcade_banner_ink))
            setTypeface(typeface, Typeface.BOLD)
        })
        overlay.addView(statusRow)
        overlay.addView(TextView(this).apply {
            text = "Small games.\nInside the shade."
            textSize = 23f
            setLineSpacing(0f, 1.06f)
            setTextColor(getColor(R.color.arcade_banner_ink))
            setTypeface(typeface, Typeface.BOLD)
        })
        overlay.addView(TextView(this).apply {
            text = "${GameRegistry.definitions.size} offline games · zero network"
            textSize = 12f
            setTextColor(getColor(R.color.arcade_banner_muted))
            setPadding(0, dp(8), 0, 0)
        })
        frame.addView(overlay)
        card.addView(frame)
        return card
    }

    private fun imageBanner(drawableRes: Int, description: String, heightDp: Int, topTag: String, headline: String): View {
        val card = MaterialCardView(this).apply {
            radius = dp(16).toFloat()
            cardElevation = dp(2).toFloat()
            strokeWidth = dp(1)
            strokeColor = getColor(R.color.arcade_banner_line)
            setCardBackgroundColor(getColor(R.color.arcade_banner_bg))
            layoutParams = LinearLayout.LayoutParams(-1, dp(heightDp)).apply { setMargins(0, 0, 0, dp(14)) }
        }
        val frame = FrameLayout(this).apply { layoutParams = FrameLayout.LayoutParams(-1, -1) }
        frame.addView(ImageView(this).apply {
            setImageResource(drawableRes)
            scaleType = ImageView.ScaleType.CENTER_CROP
            contentDescription = description
            layoutParams = FrameLayout.LayoutParams(-1, -1)
        })
        if (topTag.isNotEmpty() || headline.isNotEmpty()) {
            frame.addView(View(this).apply {
                background = GradientDrawable(
                    GradientDrawable.Orientation.LEFT_RIGHT,
                    intArrayOf(Color.parseColor("#E6151515"), Color.parseColor("#99151515"), Color.parseColor("#22151515")),
                )
                layoutParams = FrameLayout.LayoutParams(-1, -1)
            })
            val overlay = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                gravity = Gravity.BOTTOM
                setPadding(dp(18), dp(14), dp(18), dp(14))
                layoutParams = FrameLayout.LayoutParams(-1, -1)
            }
            if (topTag.isNotEmpty()) {
                overlay.addView(TextView(this).apply {
                    text = topTag
                    textSize = 10f
                    letterSpacing = 0.1f
                    setTextColor(getColor(R.color.arcade_violet_dark))
                    setTypeface(typeface, Typeface.BOLD)
                })
            }
            if (headline.isNotEmpty()) {
                overlay.addView(TextView(this).apply {
                    text = headline
                    textSize = 19f
                    setTextColor(getColor(R.color.arcade_banner_ink))
                    setTypeface(typeface, Typeface.BOLD)
                    setPadding(0, dp(2), 0, 0)
                })
            }
            frame.addView(overlay)
        }
        card.addView(frame)
        return card
    }

    private fun progressCard(): View {
        val level = store.arcadeLevel()
        val xp = store.arcadeXpIntoLevel()
        val total = store.totalXp()
        val totalPlays = GameRegistry.definitions.sumOf { store.statsFor(it.id).plays }
        val totalCompleted = GameRegistry.definitions.sumOf { store.statsFor(it.id).roundsCompleted }
        val bar = ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal).apply {
            max = 100
            progressDrawable = getDrawable(R.drawable.bg_progress_track)
            layoutParams = LinearLayout.LayoutParams(-1, dp(8)).apply { setMargins(0, dp(8), 0, dp(6)) }
            contentDescription = "$xp percent toward arcade level ${level + 1}"
        }
        animateProgress(bar, xp)
        return LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(18), dp(16), dp(18), dp(16))
            setBackgroundResource(R.drawable.bg_card)
            val topRow = LinearLayout(context).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
            }
            topRow.addView(TextView(context).apply {
                text = "ARCADE LEVEL $level"
                textSize = 11f
                letterSpacing = 0.08f
                setTextColor(getColor(R.color.arcade_orange))
                setTypeface(typeface, Typeface.BOLD)
                layoutParams = LinearLayout.LayoutParams(0, -2, 1f)
            })
            topRow.addView(TextView(context).apply {
                text = "$total XP"
                textSize = 12f
                setTextColor(getColor(R.color.arcade_ink))
                setTypeface(typeface, Typeface.BOLD)
                setPadding(dp(8), dp(3), dp(8), dp(3))
                setBackgroundResource(R.drawable.bg_badge_subtle)
            })
            addView(topRow)
            addView(bar)
            addView(TextView(context).apply {
                text = "${100 - xp} XP to Level ${level + 1}  ·  $totalPlays plays  ·  $totalCompleted cleared"
                textSize = 12f
                setTextColor(getColor(R.color.arcade_on_surface_variant))
            })
            layoutParams = LinearLayout.LayoutParams(-1, -2).apply { setMargins(0, 0, 0, dp(16)) }
        }
    }

    private fun onboardingCard(): View = LinearLayout(this).apply {
        orientation = LinearLayout.VERTICAL
        setPadding(dp(20), dp(18), dp(20), dp(18))
        setBackgroundResource(R.drawable.bg_card_selected)
        addView(TextView(context).apply {
            text = "QUICK START"
            textSize = 10f
            letterSpacing = 0.1f
            setTextColor(getColor(R.color.arcade_orange))
            setTypeface(typeface, Typeface.BOLD)
        })
        addView(TextView(context).apply {
            text = "Start small. Play from the shade."
            textSize = 20f
            setTextColor(getColor(R.color.arcade_ink))
            setTypeface(typeface, Typeface.BOLD)
            setPadding(0, dp(4), 0, 0)
        })
        addView(TextView(context).apply {
            text = "1  Choose any of the ${GameRegistry.definitions.size} offline games\n2  Tap Start notification\n3  Pull down and expand AdBreak Arcade\n4  Play with native notification buttons"
            textSize = 14f
            setLineSpacing(dp(3).toFloat(), 1f)
            setTextColor(getColor(R.color.arcade_on_surface_variant))
            setPadding(0, dp(8), 0, dp(12))
        })
        val row = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        row.addView(primaryButton("Got it") {
            store.onboardingCompleted = true
            showHome()
        }.apply {
            layoutParams = LinearLayout.LayoutParams(0, dp(48), 1f).apply { marginEnd = dp(8) }
        })
        row.addView(secondaryButton("Skip") {
            store.onboardingCompleted = true
            showHome()
        }.apply {
            layoutParams = LinearLayout.LayoutParams(-2, dp(48))
        })
        addView(row)
        layoutParams = LinearLayout.LayoutParams(-1, -2).apply { setMargins(0, 0, 0, dp(16)) }
    }

    private fun statusBanner(message: String, isLive: Boolean = false): View = LinearLayout(this).apply {
        orientation = LinearLayout.HORIZONTAL
        gravity = Gravity.CENTER_VERTICAL
        setPadding(dp(16), dp(14), dp(16), dp(14))
        setBackgroundResource(if (isLive) R.drawable.bg_card_selected else R.drawable.bg_card)
        addView(View(context).apply {
            background = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                setColor(getColor(if (isLive) R.color.arcade_orange else R.color.arcade_olive))
            }
            layoutParams = LinearLayout.LayoutParams(dp(8), dp(8)).apply { marginEnd = dp(12) }
        })
        addView(TextView(context).apply {
            text = message
            textSize = 13f
            setTextColor(getColor(R.color.arcade_on_surface_variant))
            layoutParams = LinearLayout.LayoutParams(0, -2, 1f)
        })
        layoutParams = LinearLayout.LayoutParams(-1, -2).apply { setMargins(0, 0, 0, dp(16)) }
    }

    private fun showHome() {
        screen = Screen.HOME
        updateNavigation()
        content.removeAllViews()
        content.addView(heroBannerCard())
        content.addView(progressCard())
        if (!store.onboardingCompleted) content.addView(onboardingCard())

        val game = store.loadGame()
        text("Continue playing", 18, true)
        card(game, true)

        val isLive = store.active && notification.canPost()
        val status = when {
            isLive -> "Notification active — expand AdBreak Arcade from the shade when you are ready."
            !notification.canPost() -> "Notifications are unavailable — allow them in Android settings to play from the shade."
            else -> "Notification inactive — tap Start notification when you want a quiet break companion."
        }
        content.addView(statusBanner(status, isLive))

        if (Build.VERSION.SDK_INT >= 33 && checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
            content.addView(primaryButton("Allow notifications") {
                pendingStartGameId = store.selectedGameId
                requestPermissions(arrayOf(Manifest.permission.POST_NOTIFICATIONS), requestCode)
            }.apply {
                layoutParams = LinearLayout.LayoutParams(-1, dp(52)).apply { bottomMargin = dp(16) }
            })
        }

        val recent = store.recentGameIds().filterNot { it == store.selectedGameId }.mapNotNull { id -> GameRegistry.definitions.firstOrNull { it.id == id } }
        if (recent.isNotEmpty()) {
            text("Recently played", 18, true)
            recent.take(3).forEach { recentGame -> card(recentGame, recentGame.id == store.selectedGameId) }
        }

        text("How it works", 18, true)
        content.addView(LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(16), dp(14), dp(16), dp(14))
            setBackgroundResource(R.drawable.bg_card)
            addView(TextView(context).apply {
                text = "Pick a game, tap Start notification, then pull down and expand AdBreak Arcade while your other app stays open. Every move is an ordinary notification button. The app never detects, skips, blocks, or manipulates ads."
                textSize = 14f
                setLineSpacing(dp(2).toFloat(), 1f)
                setTextColor(getColor(R.color.arcade_on_surface_variant))
            })
            layoutParams = LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = dp(16) }
        })
        animateScreenEntrance()
    }

    private fun showLibrary() {
        screen = Screen.LIBRARY
        updateNavigation()
        content.removeAllViews()
        val count = GameRegistry.definitions.size
        content.addView(
            imageBanner(
                R.drawable.banner_shelf,
                "Minimalist hardware cartridges representing the six game families",
                148,
                "THE SHELF · $count GAMES",
                "Six families. Zero bloat.",
            )
        )
        val definitions = GameRegistry.definitions
        var selectedFamily: GameFamily? = null
        val search = EditText(this).apply {
            hint = "Search games by name or mechanic"
            contentDescription = "Search the arcade shelf"
            minHeight = dp(52)
            setSingleLine(true)
            setTextColor(getColor(R.color.arcade_ink))
            setHintTextColor(getColor(R.color.arcade_on_surface_variant))
            setPadding(dp(16), 0, dp(16), 0)
            setBackgroundResource(R.drawable.bg_card)
            layoutParams = LinearLayout.LayoutParams(-1, -2).apply { setMargins(0, 0, 0, dp(10)) }
        }
        content.addView(search)

        val filterRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        val filterScroller = HorizontalScrollView(this).apply {
            isHorizontalScrollBarEnabled = false
            addView(filterRow, FrameLayout.LayoutParams(-2, dp(52)))
            layoutParams = LinearLayout.LayoutParams(-1, dp(52)).apply { setMargins(0, 0, 0, dp(8)) }
        }
        content.addView(filterScroller)

        val resultSummary = textView("", 12, false).apply {
            setTextColor(getColor(R.color.arcade_on_surface_variant))
            setPadding(0, 0, 0, dp(8))
        }
        content.addView(resultSummary)
        val results = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        content.addView(results)

        val families = listOf<GameFamily?>(null) + GameFamily.entries
        lateinit var renderLibrary: () -> Unit
        fun renderFilters() {
            filterRow.removeAllViews()
            families.forEach { family ->
                val label = family?.label ?: "All"
                val isSelected = selectedFamily == family
                filterRow.addView(MaterialButton(this).apply {
                    text = label
                    isAllCaps = false
                    minHeight = dp(40)
                    minWidth = dp(0)
                    insetTop = 0
                    insetBottom = 0
                    setPadding(dp(14), 0, dp(14), 0)
                    backgroundTintList = null
                    contentDescription = "Filter by ${if (family == null) "all families" else "${family.label} games"}"
                    setTextColor(getColor(if (isSelected) R.color.notification_on_accent else R.color.arcade_on_surface_variant))
                    setBackgroundResource(if (isSelected) R.drawable.bg_chip_selected else R.drawable.bg_chip_default)
                    layoutParams = LinearLayout.LayoutParams(-2, dp(40)).apply { marginEnd = dp(8) }
                    setOnClickListener {
                        it.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                        selectedFamily = family
                        renderFilters()
                        renderLibrary()
                    }
                })
            }
        }
        fun matches(game: ArcadeGame): Boolean {
            val query = search.text?.toString()?.trim().orEmpty()
            val haystack = "${game.title} ${game.description} ${GamePresentationCatalog.forGame(game.id).family.label}".lowercase()
            return (query.isBlank() || haystack.contains(query.lowercase())) &&
                (selectedFamily == null || GamePresentationCatalog.forGame(game.id).family == selectedFamily)
        }
        fun addSectionTitle(title: String) {
            results.addView(textView(title, 18, true).apply { setPadding(0, dp(8), 0, dp(8)) })
        }
        fun addGames(games: List<ArcadeGame>) {
            games.forEach { game -> card(game, game.id == store.selectedGameId, results) }
        }
        renderLibrary = render@{
            results.removeAllViews()
            val visible = definitions.filter(::matches)
            val queryActive = search.text?.toString()?.trim().orEmpty().isNotBlank() || selectedFamily != null
            resultSummary.text = if (queryActive) "Showing ${visible.size} of ${definitions.size} games" else "${definitions.size} games · search by mechanic or choose a family"
            if (visible.isEmpty()) {
                results.addView(statusBanner("No game matches that search. Try a different mechanic or choose All."))
                return@render
            }
            if (queryActive) {
                addSectionTitle("Matching games")
                addGames(visible)
                return@render
            }
            val favorites = visible.filter { store.isFavorite(it.id) }
            if (favorites.isNotEmpty()) {
                addSectionTitle("Favorites")
                addGames(favorites)
            }
            val favoriteIds = favorites.map { it.id }.toSet()
            val recent = store.recentGameIds().filterNot { it in favoriteIds }
                .mapNotNull { id -> visible.firstOrNull { it.id == id } }
            if (recent.isNotEmpty()) {
                addSectionTitle("Recent")
                addGames(recent)
            }
            addSectionTitle("All games")
            val excludedIds = (favorites.map { it.id } + recent.map { it.id }).toSet()
            addGames(visible.filterNot { it.id in excludedIds })
        }
        renderFilters()
        renderLibrary()
        search.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) = Unit
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) = renderLibrary()
            override fun afterTextChanged(s: Editable?) = Unit
        })
        animateScreenEntrance()
    }

    private fun showScores() {
        screen = Screen.SCORES
        updateNavigation()
        content.removeAllViews()
        heading("Your run, kept local", "Best runs stay on this device. Nothing is uploaded.")
        content.addView(progressCard())

        val totalRecords = GameRegistry.definitions.count { store.recordFor(it.id) != null }
        val totalFavs = store.favoriteGameIds().size
        val totalActions = GameRegistry.definitions.sumOf { store.statsFor(it.id).actions }
        val kpiRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            layoutParams = LinearLayout.LayoutParams(-1, -2).apply { setMargins(0, 0, 0, dp(16)) }
        }
        listOf(
            "RECORDS" to "$totalRecords/${GameRegistry.definitions.size}",
            "ACTIONS" to "$totalActions",
            "FAVORITES" to "$totalFavs",
        ).forEachIndexed { idx, (label, value) ->
            kpiRow.addView(LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                gravity = Gravity.CENTER_HORIZONTAL
                setPadding(dp(10), dp(14), dp(10), dp(14))
                setBackgroundResource(R.drawable.bg_stat_tile)
                addView(TextView(context).apply {
                    text = value
                    textSize = 20f
                    setTextColor(getColor(R.color.arcade_orange))
                    setTypeface(typeface, Typeface.BOLD)
                })
                addView(TextView(context).apply {
                    text = label
                    textSize = 10f
                    letterSpacing = 0.08f
                    setTextColor(getColor(R.color.arcade_on_surface_variant))
                    setTypeface(typeface, Typeface.BOLD)
                    setPadding(0, dp(2), 0, 0)
                })
                layoutParams = LinearLayout.LayoutParams(0, -2, 1f).apply {
                    if (idx < 2) marginEnd = dp(8)
                }
            })
        }
        content.addView(kpiRow)

        GameRegistry.definitions.forEach { definition ->
            val game = store.loadGame(definition.id)
            val stats = store.statsFor(definition.id)
            val presentation = GamePresentationCatalog.forGame(definition.id)
            val block = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                setPadding(dp(16), dp(14), dp(16), dp(14))
                setBackgroundResource(R.drawable.bg_card)
            }
            val headRow = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
            }
            headRow.addView(motifBadge(presentation.motif, presentation.family))
            headRow.addView(TextView(this).apply {
                text = definition.title
                textSize = 16f
                setTextColor(getColor(R.color.arcade_ink))
                setTypeface(typeface, Typeface.BOLD)
                layoutParams = LinearLayout.LayoutParams(0, -2, 1f)
            })
            store.recordFor(definition.id)?.let { best ->
                headRow.addView(TextView(this).apply {
                    text = "BEST ${best.value}"
                    textSize = 10f
                    letterSpacing = 0.06f
                    setTextColor(getColor(R.color.arcade_orange))
                    setTypeface(typeface, Typeface.BOLD)
                    setPadding(dp(8), dp(3), dp(8), dp(3))
                    setBackgroundResource(R.drawable.bg_badge_subtle)
                })
            }
            block.addView(headRow)
            block.addView(TextView(this).apply {
                val state = game.render()
                text = if (stats.actions == 0) "No run yet — play from the notification to set a record." else "${state.feedback}\n${state.scoreLine}"
                textSize = 13f
                setTextColor(getColor(R.color.arcade_on_surface_variant))
                setPadding(0, dp(8), 0, 0)
            })
            block.addView(TextView(this).apply {
                val best = store.recordFor(definition.id)
                text = listOfNotNull(best?.let { "${it.label}: ${it.value}" }, "${stats.plays} plays · ${stats.roundsCompleted} completed").joinToString("  ·  ")
                textSize = 12f
                setTextColor(getColor(R.color.arcade_on_surface_variant))
                setPadding(0, dp(6), 0, 0)
            })
            content.addView(block, LinearLayout.LayoutParams(-1, -2).apply { setMargins(0, 0, 0, dp(10)) })
        }
        animateScreenEntrance()
    }

    private fun showSettings() {
        screen = Screen.SETTINGS
        updateNavigation()
        content.removeAllViews()
        heading("Settings", "Keep the arcade quiet, clear, and under your control.")

        text("Notifications", 18, true)
        content.addView(statusBanner(notificationStatus(), store.active && notification.canPost()))
        content.addView(primaryButton("Open notification settings") { openNotificationSettings() }.apply {
            layoutParams = LinearLayout.LayoutParams(-1, dp(50)).apply { bottomMargin = dp(8) }
        })
        content.addView(secondaryButton("Stop active notification") { notification.stop(); showSettings() }.apply {
            layoutParams = LinearLayout.LayoutParams(-1, dp(50)).apply { bottomMargin = dp(18) }
        })

        text("Appearance", 18, true)
        text("Follow the system theme or pin a fixed light/dark surface.", 14, false)
        val themeRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            layoutParams = LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = dp(18) }
        }
        listOf("system" to "System", "light" to "Light", "dark" to "Dark").forEachIndexed { idx, (mode, label) ->
            val active = store.themeMode == mode
            themeRow.addView(MaterialButton(this).apply {
                text = label
                isAllCaps = false
                isSelected = active
                backgroundTintList = null
                setTextColor(getColor(if (active) R.color.notification_on_accent else R.color.arcade_on_surface_variant))
                setBackgroundResource(if (active) R.drawable.bg_chip_selected else R.drawable.bg_chip_default)
                setOnClickListener {
                    it.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                    setThemeMode(mode)
                }
                layoutParams = LinearLayout.LayoutParams(0, dp(48), 1f).apply {
                    if (idx < 2) marginEnd = dp(8)
                }
            })
        }
        content.addView(themeRow)

        text("Smart App Triggers", 18, true)
        text(if (store.smartTriggersEnabled) "Enabled — selected app launches are checked on the next available lifecycle poll." else "Disabled — no app-usage polling is active.", 14, false)
        content.addView(secondaryButton("Configure Smart App Triggers") { showSmartTriggers() }.apply {
            layoutParams = LinearLayout.LayoutParams(-1, dp(50)).apply { bottomMargin = dp(18) }
        })

        text("Local game data", 18, true)
        text("Reset starts a fresh round. Local arcade stats and progression stay on device.", 14, false)
        content.addView(secondaryButton("Reset selected game") {
            if (store.active && store.sessionGameId == store.selectedGameId) notification.stop()
            store.resetGame(store.selectedGameId)
            showSettings()
        }.apply {
            layoutParams = LinearLayout.LayoutParams(-1, dp(50)).apply { bottomMargin = dp(8) }
        })
        content.addView(secondaryButton("Clear selected game history") {
            if (store.active && store.sessionGameId == store.selectedGameId) notification.stop()
            store.clearGameHistory(store.selectedGameId)
            showSettings()
        }.apply {
            layoutParams = LinearLayout.LayoutParams(-1, dp(50)).apply { bottomMargin = dp(12) }
        })
        animateScreenEntrance()
    }

    private fun showSmartTriggers() {
        screen = Screen.SMART_TRIGGERS
        updateNavigation()
        content.removeAllViews()
        val service = triggerService()
        heading("Smart App Triggers", "Prepare the game notification when a selected app becomes foreground-visible, where Android permits a lifecycle poll.")
        text("Opt-in and best effort. Usage access reveals only selected package foreground transitions to this feature; it does not inspect app content or detect advertisements.", 14, false)
        content.addView(statusBanner("Usage access: ${if (service.hasUsageAccess()) "Granted" else "Needed"}", service.hasUsageAccess()))
        content.addView(primaryButton("Open Usage Access settings") { startActivity(SmartTriggerSettings.usageAccessIntent()) }.apply {
            layoutParams = LinearLayout.LayoutParams(-1, dp(50)).apply { bottomMargin = dp(12) }
        })

        val enabled = SwitchMaterial(this).apply {
            text = "Enable Smart App Triggers"
            isChecked = store.smartTriggersEnabled
            minHeight = dp(52)
        }
        content.addView(enabled)

        text("Game to prepare", 16, true)
        val gameDefinitions = GameRegistry.definitions
        val gameSpinner = Spinner(this).apply {
            adapter = ArrayAdapter(this@MainActivity, android.R.layout.simple_spinner_item, gameDefinitions.map { it.title }).also {
                it.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item)
            }
            setSelection(gameDefinitions.indexOfFirst { it.id == store.smartTriggerGameId }.coerceAtLeast(0))
            minimumHeight = dp(52)
        }
        content.addView(gameSpinner)

        text("Cooldown", 16, true)
        val cooldownOptions = listOf(30_000L to "30 seconds", 60_000L to "1 minute", 120_000L to "2 minutes", 300_000L to "5 minutes")
        val cooldownSpinner = Spinner(this).apply {
            adapter = ArrayAdapter(this@MainActivity, android.R.layout.simple_spinner_item, cooldownOptions.map { it.second }).also {
                it.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item)
            }
            setSelection(cooldownOptions.indexOfFirst { it.first == store.smartTriggerCooldownMillis }.coerceAtLeast(0))
            minimumHeight = dp(52)
        }
        content.addView(cooldownSpinner)

        text("Choose apps", 16, true)
        val search = EditText(this).apply {
            hint = "Search installed apps"
            minHeight = dp(52)
            setPadding(dp(14), 0, dp(14), 0)
            setBackgroundResource(R.drawable.bg_card)
            contentDescription = "Search installed apps"
            layoutParams = LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = dp(8) }
        }
        content.addView(search)
        val appList = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        content.addView(appList)

        val apps = service.discoverApps()
        val selectedPackages = service.selectedPackageNames().toMutableSet()
        fun renderApps(query: String) {
            appList.removeAllViews()
            apps.filter { it.label.contains(query, ignoreCase = true) || it.packageName.contains(query, ignoreCase = true) }
                .forEach { app -> appList.addView(appRow(app, selectedPackages)) }
            if (appList.childCount == 0) textInto(appList, "No matching launchable apps.", 14, false)
        }
        renderApps("")
        search.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) = Unit
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) { renderApps(s?.toString().orEmpty()) }
            override fun afterTextChanged(s: Editable?) = Unit
        })

        content.addView(primaryButton("Save selection") {
            store.smartTriggersEnabled = enabled.isChecked
            store.smartTriggerGameId = gameDefinitions[gameSpinner.selectedItemPosition].id
            store.smartTriggerCooldownMillis = cooldownOptions[cooldownSpinner.selectedItemPosition].first
            service.setSelectedPackageNames(selectedPackages.intersect(apps.map { it.packageName }.toSet()))
            service.clearRuntimeHistory()
            showSettings()
        }.apply { layoutParams = LinearLayout.LayoutParams(-1, dp(50)).apply { topMargin = dp(10); bottomMargin = dp(8) } })
        content.addView(secondaryButton("Disable auto-trigger") {
            store.smartTriggersEnabled = false
            enabled.isChecked = false
            showSettings()
        }.apply { layoutParams = LinearLayout.LayoutParams(-1, dp(50)).apply { bottomMargin = dp(8) } })
        content.addView(secondaryButton("Test notification now") {
            startGame(gameDefinitions[gameSpinner.selectedItemPosition].id)
        }.apply { layoutParams = LinearLayout.LayoutParams(-1, dp(50)).apply { bottomMargin = dp(8) } })
        content.addView(secondaryButton("Clear selected apps") {
            selectedPackages.clear()
            service.clearSelectedPackageNames()
            renderApps(search.text?.toString().orEmpty())
        }.apply { layoutParams = LinearLayout.LayoutParams(-1, dp(50)).apply { bottomMargin = dp(8) } })
        content.addView(secondaryButton("Clear trigger history") { service.clearRuntimeHistory() }.apply {
            layoutParams = LinearLayout.LayoutParams(-1, dp(50)).apply { bottomMargin = dp(8) }
        })
        content.addView(secondaryButton("Back to Settings") { showSettings() }.apply {
            layoutParams = LinearLayout.LayoutParams(-1, dp(50))
        })
        animateScreenEntrance()
    }

    private fun appRow(app: SelectableLaunchableApp, selectedPackages: MutableSet<String>): View {
        val row = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(0, dp(4), 0, dp(4))
        }
        val icon = ImageView(this).apply {
            layoutParams = LinearLayout.LayoutParams(dp(40), dp(40)).apply { marginEnd = dp(8) }
            setImageDrawable(runCatching { packageManager.getApplicationIcon(app.packageName) }.getOrNull() ?: getDrawable(R.drawable.ic_launcher))
            contentDescription = null
        }
        val check = CheckBox(this).apply {
            text = app.label
            contentDescription = "${app.label}, package ${app.packageName}"
            isChecked = app.packageName in selectedPackages
            minHeight = dp(52)
            layoutParams = LinearLayout.LayoutParams(0, -2, 1f)
            setOnCheckedChangeListener { _, checked -> if (checked) selectedPackages += app.packageName else selectedPackages -= app.packageName }
        }
        row.addView(icon)
        row.addView(check)
        row.setOnClickListener { check.isChecked = !check.isChecked }
        row.importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO
        return row
    }

    private fun pollSmartTrigger() {
        if (!::store.isInitialized || !store.smartTriggersEnabled) return
        when (triggerService().poll()) {
            is SmartTriggerPollResult.Triggered -> {
                store.select(store.smartTriggerGameId)
                notification.show()
            }
            else -> Unit
        }
    }

    private fun triggerService(): SmartAppTriggerService = SmartAppTriggerServiceFactory.create(
        this,
        SmartTriggerConfig(cooldownMillis = store.smartTriggerCooldownMillis),
    )

    private fun startGame(gameId: String) {
        store.select(gameId)
        if (Build.VERSION.SDK_INT >= 33 && checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
            pendingStartGameId = gameId
            requestPermissions(arrayOf(Manifest.permission.POST_NOTIFICATIONS), requestCode)
            return
        }
        if (notification.show()) showHome() else showSettings()
    }

    private fun notificationStatus(): String = when {
        Build.VERSION.SDK_INT >= 33 && checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED -> "Permission needed — allow notifications to play from the shade."
        !notification.canPost() -> "Notifications or the arcade channel are disabled in Android settings."
        store.active -> if (store.paused) "Active and paused." else "Active and ready in the notification shade."
        else -> "Allowed but not running."
    }

    private fun openNotificationSettings() {
        val intent = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
            android.content.Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
                .putExtra(Settings.EXTRA_APP_PACKAGE, packageName)
        } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            android.content.Intent(Settings.ACTION_CHANNEL_NOTIFICATION_SETTINGS)
                .putExtra(Settings.EXTRA_APP_PACKAGE, packageName)
                .putExtra(Settings.EXTRA_CHANNEL_ID, NotificationController.CHANNEL_ID)
        } else {
            android.content.Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
                .putExtra(Settings.EXTRA_APP_PACKAGE, packageName)
        }
        startActivity(intent)
    }

    private fun showAbout() {
        screen = Screen.ABOUT
        updateNavigation()
        content.removeAllViews()
        content.addView(
            imageBanner(
                R.drawable.banner_about,
                "AdBreak Arcade — Offline by design, 25 notification-first games",
                138,
                "",
                "",
            )
        )
        heading("About AdBreak Arcade", "A small, offline arcade for the moments between everything else.")
        topic("Notification-first play", "Every move is a normal notification control. Expand the notification when you want to play, then return to the app you were already using.")
        topic("Offline by default", "The games, scores, and saved state stay on this device. There is no account, analytics, or declared network permission.")
        topic("Respectful boundaries", "AdBreak Arcade does not detect, block, skip, overlay, or manipulate advertisements or other apps.")
        topic("Smart App Triggers", "Optional Usage access lets you select apps whose foreground transitions can prepare the notification on a best-effort basis. Off until you enable it.")
        topic("Version ${BuildConfig.VERSION_NAME}", "Build code ${BuildConfig.VERSION_CODE} · Native Kotlin & RemoteViews · Apache License 2.0.")
        animateScreenEntrance()
    }

    private fun setThemeMode(mode: String) {
        store.themeMode = mode
        AppCompatDelegate.setDefaultNightMode(when (mode) {
            "light" -> AppCompatDelegate.MODE_NIGHT_NO
            "dark" -> AppCompatDelegate.MODE_NIGHT_YES
            else -> AppCompatDelegate.MODE_NIGHT_FOLLOW_SYSTEM
        })
        showSettings()
    }

    private fun topic(title: String, body: String) {
        val block = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(18), dp(16), dp(18), dp(16))
            setBackgroundResource(R.drawable.bg_card)
        }
        block.addView(TextView(this).apply {
            text = title
            textSize = 16f
            setTextColor(getColor(R.color.arcade_ink))
            setTypeface(typeface, Typeface.BOLD)
        })
        block.addView(TextView(this).apply {
            text = body
            textSize = 14f
            setLineSpacing(dp(2).toFloat(), 1f)
            setTextColor(getColor(R.color.arcade_on_surface_variant))
            setPadding(0, dp(6), 0, 0)
        })
        content.addView(block, LinearLayout.LayoutParams(-1, -2).apply { setMargins(0, 0, 0, dp(10)) })
    }

    private fun heading(title: String, subtitle: String) {
        content.addView(textView("ADBREAK ARCADE  ·  ${screen.name.replace('_', ' ')}", 11, true).apply {
            setTextColor(getColor(R.color.arcade_orange))
            letterSpacing = 0.08f
            setPadding(0, 0, 0, dp(6))
        })
        val titleView = textView(title, 28, true)
        ViewCompat.setAccessibilityHeading(titleView, true)
        content.addView(titleView)
        text(subtitle, 15, false)
    }

    private fun motifBadge(motif: String, family: GameFamily): View = TextView(this).apply {
        text = motif
        textSize = 16f
        gravity = Gravity.CENTER
        setTextColor(getColor(R.color.arcade_on_violet))
        background = GradientDrawable().apply {
            shape = GradientDrawable.RECTANGLE
            cornerRadius = dp(10).toFloat()
            setColor(getColor(family.accent))
        }
        layoutParams = LinearLayout.LayoutParams(dp(44), dp(38)).apply { marginEnd = dp(12) }
    }

    private fun card(game: ArcadeGame, selected: Boolean, parent: LinearLayout = content) {
        val presentation = GamePresentationCatalog.forGame(game.id)
        val block = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(18), dp(16), dp(18), dp(16))
            setBackgroundResource(if (selected) R.drawable.bg_card_selected else R.drawable.bg_card)
        }
        val top = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        top.addView(motifBadge(presentation.motif, presentation.family))
        top.addView(TextView(this).apply {
            text = "${presentation.family.label.uppercase()}  ·  ${if (selected) "SELECTED" else "READY"}"
            textSize = 11f
            letterSpacing = 0.06f
            setTextColor(getColor(if (selected) R.color.arcade_orange else R.color.arcade_on_surface_variant))
            setTypeface(typeface, Typeface.BOLD)
            layoutParams = LinearLayout.LayoutParams(0, -2, 1f)
        })
        val fav = store.isFavorite(game.id)
        top.addView(MaterialButton(this).apply {
            text = if (fav) "★" else "☆"
            textSize = 18f
            isAllCaps = false
            minWidth = dp(48)
            minHeight = dp(48)
            insetTop = 0
            insetBottom = 0
            setPadding(0, 0, 0, 0)
            backgroundTintList = null
            setBackgroundResource(android.R.color.transparent)
            setTextColor(getColor(if (fav) R.color.arcade_orange else R.color.arcade_on_surface_variant))
            contentDescription = if (fav) "Remove ${game.title} from favorites" else "Add ${game.title} to favorites"
            setOnClickListener {
                it.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                store.toggleFavorite(game.id)
                if (screen == Screen.HOME) showHome() else showLibrary()
            }
        })
        block.addView(top)
        block.addView(TextView(this).apply {
            text = game.title
            textSize = 20f
            setTextColor(getColor(R.color.arcade_ink))
            setTypeface(typeface, Typeface.BOLD)
            setPadding(0, dp(10), 0, 0)
        })
        block.addView(TextView(this).apply {
            text = game.description
            textSize = 14f
            setTextColor(getColor(R.color.arcade_on_surface_variant))
            setPadding(0, dp(5), 0, dp(10))
        })
        if (selected) {
            val state = store.loadGame(game.id).render()
            block.addView(TextView(this).apply {
                text = state.subtitle
                textSize = 13f
                setTextColor(getColor(R.color.arcade_on_primary_container))
                setTypeface(typeface, Typeface.BOLD)
                setPadding(0, 0, 0, dp(6))
            })
            state.progress?.takeIf { it.maximum > 0 }?.let { objective ->
                val bar = ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal).apply {
                    max = objective.maximum
                    progressDrawable = getDrawable(R.drawable.bg_progress_track)
                    contentDescription = "${objective.label}: ${objective.current} of ${objective.maximum}"
                    layoutParams = LinearLayout.LayoutParams(-1, dp(7)).apply { bottomMargin = dp(8) }
                }
                animateProgress(bar, objective.current)
                block.addView(bar)
            }
        }
        store.recordFor(game.id)?.let { best ->
            block.addView(TextView(this).apply {
                text = "Personal best · ${best.label} ${best.value}"
                textSize = 12f
                setTextColor(getColor(R.color.arcade_on_surface_variant))
                setPadding(0, 0, 0, dp(8))
            })
        }
        val actions = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        if (!selected) {
            actions.addView(secondaryButton("Select") {
                store.select(game.id)
                showLibrary()
            }.apply {
                layoutParams = LinearLayout.LayoutParams(-2, dp(48)).apply { marginEnd = dp(8) }
            })
        }
        actions.addView(primaryButton(if (selected) "Start notification" else "Play in shade") {
            startGame(game.id)
        }.apply {
            layoutParams = LinearLayout.LayoutParams(0, dp(48), 1f)
        })
        block.addView(actions)
        parent.addView(block, LinearLayout.LayoutParams(-1, -2).apply { setMargins(0, 0, 0, dp(12)) })
    }

    private fun text(value: String, size: Int, bold: Boolean) {
        content.addView(textView(value, size, bold).apply {
            if (bold && size >= 18) ViewCompat.setAccessibilityHeading(this, true)
            if (!bold) setTextColor(getColor(R.color.arcade_on_surface_variant))
            setPadding(0, 0, 0, dp(10))
        })
    }

    private fun textInto(parent: LinearLayout, value: String, size: Int, bold: Boolean) {
        parent.addView(textView(value, size, bold).apply { setPadding(0, dp(8), 0, dp(12)) })
    }

    private fun textView(value: String, size: Int, bold: Boolean) = TextView(this).apply {
        text = value
        textSize = size.toFloat()
        setTextColor(getColor(R.color.arcade_ink))
        if (bold) setTypeface(typeface, Typeface.BOLD)
    }

    private fun primaryButton(label: String, click: () -> Unit) = MaterialButton(this).apply {
        text = label
        isAllCaps = false
        minHeight = dp(48)
        insetTop = 0
        insetBottom = 0
        backgroundTintList = null
        setBackgroundResource(R.drawable.bg_chip_selected)
        setTextColor(getColor(R.color.notification_on_accent))
        setTypeface(typeface, Typeface.BOLD)
        attachPressMotion(this)
        setOnClickListener {
            it.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
            click()
        }
    }

    private fun secondaryButton(label: String, click: () -> Unit) = MaterialButton(this).apply {
        text = label
        isAllCaps = false
        minHeight = dp(48)
        insetTop = 0
        insetBottom = 0
        backgroundTintList = null
        setBackgroundResource(R.drawable.bg_chip_default)
        setTextColor(getColor(R.color.arcade_ink))
        attachPressMotion(this)
        setOnClickListener {
            it.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
            click()
        }
    }

    private fun dp(value: Int) = (value * resources.displayMetrics.density).roundToInt()

    override fun onRequestPermissionsResult(requestCode: Int, permissions: Array<out String>, grantResults: IntArray) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        if (requestCode == this.requestCode && grantResults.firstOrNull() == PackageManager.PERMISSION_GRANTED) {
            val gameId = pendingStartGameId
            pendingStartGameId = null
            if (gameId != null && store.active && store.sessionGameId != gameId) notification.stop()
            if (gameId != null) store.select(gameId)
            if (gameId != null && notification.show()) showHome() else showSettings()
        } else if (requestCode == this.requestCode) {
            pendingStartGameId = null
            showSettings()
        }
    }

    companion object {
        private const val KEY_SCREEN = "screen"
    }
}

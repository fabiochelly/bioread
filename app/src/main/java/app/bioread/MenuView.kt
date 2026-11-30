package app.bioread

import android.app.AlertDialog
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.drawable.GradientDrawable
import android.text.InputType
import android.text.TextUtils
import android.view.Gravity
import android.view.View
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView

/**
 * Options, ouvertes d'un tap au centre du livre ou depuis l'accueil. Feuille basse en trois
 * groupes (texte, traduction, page) : réglages numériques en grille de pavés « − valeur + »
 * repérés par une icône, choix exclusifs en barres segmentées, bascule pour la traduction.
 * Uniquement des traits fins et des aplats pleins, sans animation : net sur encre électronique.
 */
class MenuView(private val host: MainActivity, private val reader: ReaderView, inReader: Boolean) : FrameLayout(host) {
    private val d = resources.displayMetrics.density
    // Habillage, déclaré avant [init] qui construit la feuille. Liseuse : traits et aplats noirs,
    // nets sur l'encre. Smartphone : surfaces pleines aux coins arrondis, sans contour ; libellés
    // et icônes d'un brun-gris discret ; une seule couleur d'accent (la terre cuite du pied de
    // page) pour ce qui est actif.
    private val flat = !Theme.eink
    private val soft = if (flat) Color.rgb(0x8A, 0x78, 0x60) else Theme.ui
    private val accent = if (flat) Theme.footIcon else Theme.ui
    private val surface = Color.rgb(0xF2, 0xE3, 0xC4)
    private val hair = if (flat) Color.rgb(0xE4, 0xD1, 0xAE) else Theme.ui
    private val panel = LinearLayout(host)
    // Colonne de l'onglet en cours de construction : les briques ([section], [grid]…) y ajoutent.
    private var col = panel

    init {
        setOnClickListener { host.hideMenu() }
        if (inReader) {
            // Dans le livre : barre haute avec le retour à l'accueil. Le texte reste visible
            // entre les deux panneaux pour juger les réglages en direct.
            val bar = LinearLayout(host)
            bar.gravity = Gravity.CENTER_VERTICAL
            bar.setBackgroundColor(Theme.bg)
            bar.isClickable = true
            bar.setPadding(dp(10), reader.topInset + dp(12), dp(20), dp(12))
            bar.addView(IconButton(host, IconButton.BACK) { host.showLibrary() })
            bar.addView(label(reader.title, true, 18f), LinearLayout.LayoutParams(0, -2, 1f).apply { leftMargin = dp(8) })
            // Batterie : icône et pourcentage, en haut à droite.
            val st = try {
                host.registerReceiver(null, android.content.IntentFilter(android.content.Intent.ACTION_BATTERY_CHANGED))
            } catch (e: Exception) {
                null
            }
            val scale = st?.getIntExtra(android.os.BatteryManager.EXTRA_SCALE, 100) ?: 100
            val level = (st?.getIntExtra(android.os.BatteryManager.EXTRA_LEVEL, -1) ?: -1).let { if (it < 0 || scale <= 0) -1 else it * 100 / scale }
            val status = st?.getIntExtra(android.os.BatteryManager.EXTRA_STATUS, -1) ?: -1
            val charging = status == android.os.BatteryManager.BATTERY_STATUS_CHARGING || status == android.os.BatteryManager.BATTERY_STATUS_FULL
            if (level in 0..100) {
                bar.addView(Battery(level, charging), LinearLayout.LayoutParams(dp(28), dp(15)).apply { leftMargin = dp(12) })
                bar.addView(label("$level %", false, 14f), LinearLayout.LayoutParams(-2, -2).apply { leftMargin = dp(6) })
            }
            val top = LinearLayout(host)
            top.orientation = LinearLayout.VERTICAL
            top.addView(bar, LinearLayout.LayoutParams(-1, -2))
            top.addView(line(2), LinearLayout.LayoutParams(-1, dp(2)))
            addView(top, LayoutParams(-1, -2, Gravity.TOP))
        } else setPadding(0, 0, 0, host.insetBottom)   // accueil : au-dessus de la barre de navigation

        panel.orientation = LinearLayout.VERTICAL
        panel.setBackgroundColor(Theme.bg)
        panel.isClickable = true
        panel.setPadding(dp(20), dp(4), dp(20), dp(16))
        // La feuille défile si elle dépasse 64 % de l'écran : le texte reste visible au-dessus.
        val scroll = object : ScrollView(host) {
            override fun onMeasure(w: Int, h: Int) {
                val max = (resources.displayMetrics.heightPixels * 0.64f).toInt()
                super.onMeasure(w, MeasureSpec.makeMeasureSpec(max, MeasureSpec.AT_MOST))
            }
        }
        scroll.isVerticalScrollBarEnabled = false
        scroll.addView(panel)
        val wrap = LinearLayout(host)
        wrap.orientation = LinearLayout.VERTICAL
        wrap.addView(line(2), LinearLayout.LayoutParams(-1, dp(2)))
        wrap.addView(scroll, LinearLayout.LayoutParams(-1, -2))
        addView(wrap, LayoutParams(-1, -2, Gravity.BOTTOM))
        build()
    }

    // ---------------------------------------------------------------- briques

    private fun dp(v: Int) = (v * d).toInt()


    private fun line(weight: Int, color: Int = hair) = View(host).apply { setBackgroundColor(color) }

    /** Fond d'un pavé : surface pleine (smartphone) ou contour fin (liseuse) ; [active] le remplit d'accent. */
    private fun box(active: Boolean = false) = if (!flat) outline(filled = active) else GradientDrawable().apply {
        setColor(if (active) accent else surface)
        cornerRadius = 12 * d
    }

    /** Icône secondaire : discrète sur smartphone, noire sur liseuse. */
    private fun icon(kind: Int, box: Int, glyph: Int) = IconButton(host, kind, box, glyph).apply { if (flat) tint = soft }

    private fun outline(radius: Int = 9, filled: Boolean = false, color: Int = Theme.ui) = GradientDrawable().apply {
        setColor(if (filled) color else Theme.bg)
        setStroke(maxOf(1, if (color == Theme.ui) dp(1) else dp(2) * 3 / 4), color)
        cornerRadius = radius * d
    }

    private fun label(text: String, bold: Boolean = false, size: Float = 15f) = TextView(host).apply {
        this.text = text
        typeface = if (bold) host.fonts.uiBold else host.fonts.ui
        textSize = size
        setTextColor(Theme.ui)
        maxLines = 1
        ellipsize = TextUtils.TruncateAt.END
    }

    /** Titre de groupe : icône, petites capitales espacées, filet qui court jusqu'au bord. */
    private fun section(icon: Int, title: String, right: View? = null, top: Int = 12) {
        val row = LinearLayout(host)
        row.gravity = Gravity.CENTER_VERTICAL
        row.setPadding(0, dp(top), 0, dp(8))
        if (icon >= 0) row.addView(icon(icon, 24, 20))
        row.addView(label(title.uppercase(), true, 11.5f).apply { letterSpacing = 0.12f; if (flat) setTextColor(soft) },
            LinearLayout.LayoutParams(-2, -2).apply { leftMargin = if (icon >= 0) dp(7) else 0; rightMargin = dp(12) })
        row.addView(line(1), LinearLayout.LayoutParams(0, maxOf(1, dp(1)), 1f))
        if (right != null) row.addView(right, LinearLayout.LayoutParams(-2, -2).apply { leftMargin = dp(12) })
        col.addView(row)
    }

    /** Boîte de choix : la valeur à gauche, un chevron fin à droite ; un toucher ouvre la liste. */
    private fun select(value: String, size: Float, onClick: () -> Unit) = LinearLayout(host).apply {
        gravity = Gravity.CENTER_VERTICAL
        background = box()
        setPadding(dp(16), 0, dp(10), 0)
        addView(label(value, false, size), LinearLayout.LayoutParams(0, -2, 1f))
        addView(icon(IconButton.DOWN, 22, 16), LinearLayout.LayoutParams(-2, -2).apply { leftMargin = dp(8) })
        setOnClickListener { onClick() }
    }

    /** Pavé de réglage : icône et nom au-dessus, pastille « − valeur + » d'un seul tenant. */
    private fun stepper(icon: Int, name: String, get: () -> Int, set: (Int) -> Unit, step: Int, min: Int, max: Int, fmt: (Int) -> String): View {
        val value = label(fmt(get()), true, 15f).apply { gravity = Gravity.CENTER }
        val color = if (flat) soft else Theme.tint(icon)   // signes « − » et « + »
        fun change(by: Int) {
            val v = (get() + by).coerceIn(min, max)
            if (v == get()) return
            set(v)
            value.text = fmt(v)
            Prefs.save()
            reader.reflow()
        }
        // Une seule zone, sans séparateurs : la moitié gauche diminue, la moitié droite augmente.
        fun sign(kind: Int) = FrameLayout(host).apply {
            addView(IconButton(host, kind, 26, 16).apply { tint = color }, LayoutParams(-2, -2, Gravity.CENTER))
        }
        val pill = object : LinearLayout(host) {
            override fun onInterceptTouchEvent(e: android.view.MotionEvent) = true

            override fun onTouchEvent(e: android.view.MotionEvent): Boolean {
                if (e.actionMasked == android.view.MotionEvent.ACTION_UP && e.y >= 0 && e.y <= height) {
                    change(if (e.x < width / 2f) -step else step)
                }
                return true
            }
        }
        pill.background = box()
        pill.gravity = Gravity.CENTER_VERTICAL
        pill.addView(sign(IconButton.MINUS), LinearLayout.LayoutParams(0, -1, 1f))
        pill.addView(value, LinearLayout.LayoutParams(0, -2, 1.5f))
        pill.addView(sign(IconButton.PLUS), LinearLayout.LayoutParams(0, -1, 1f))

        val head = LinearLayout(host)
        head.gravity = Gravity.CENTER_VERTICAL
        head.addView(icon(icon, 24, 20))
        head.addView(label(name, false, 13f).apply { setTextColor(soft) }, LinearLayout.LayoutParams(-2, -2).apply { leftMargin = dp(6) })

        val cell = LinearLayout(host)
        cell.orientation = LinearLayout.VERTICAL
        cell.addView(head)
        cell.addView(pill, LinearLayout.LayoutParams(-1, dp(44)).apply { topMargin = dp(5) })
        return cell
    }

    /** Pavé sans icône, aligné sur ceux des curseurs : nom au-dessus, [body] sur la hauteur d'une pastille. */
    private fun cell(name: String, body: View, action: Int = -1, onAction: (() -> Unit)? = null): View {
        val cell = LinearLayout(host)
        cell.orientation = LinearLayout.VERTICAL
        val head = LinearLayout(host)
        head.gravity = Gravity.CENTER_VERTICAL
        head.addView(label(name, false, 13f).apply { setTextColor(soft) }, LinearLayout.LayoutParams(0, -2, 1f))
        if (onAction != null) {
            // Action liée au réglage, au bout du nom : « Comparer » et son icône (l'icône seule
            // sur un écran étroit). Toute la ligne du nom y répond.
            if (resources.displayMetrics.widthPixels / d >= 480) head.addView(label("Comparer", false, 13f).apply { setTextColor(soft) })
            head.addView(icon(action, 28, 18), LinearLayout.LayoutParams(-2, dp(24)).apply { leftMargin = dp(2) })
            head.setOnClickListener { onAction() }
        }
        cell.addView(head, LinearLayout.LayoutParams(-1, dp(24)))
        cell.addView(body, LinearLayout.LayoutParams(-1, dp(44)).apply { topMargin = dp(5) })
        return cell
    }

    /** 13 → « 1,3 ». */
    private fun tenths(v: Int) = if (v % 10 == 0) "${v / 10}" else "${v / 10},${v % 10}"

    /** Range les pavés sur trois colonnes (deux sur un écran étroit). */
    private fun grid(cells: List<View>) {
        val columns = if (resources.displayMetrics.widthPixels / d >= 340) 3 else 2
        var i = 0
        while (i < cells.size) {
            val row = LinearLayout(host)
            for (k in 0 until columns) {
                val lp = LinearLayout.LayoutParams(0, -2, 1f)
                if (k > 0) lp.leftMargin = dp(10)
                row.addView(if (i + k < cells.size) cells[i + k] else View(host), lp)
            }
            col.addView(row, LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = dp(10) })
            i += columns
        }
    }

    /** Barre segmentée : un seul choix actif, affiché en aplat plein. [onSelect] renvoie false pour refuser. */
    private inner class Segmented(options: Array<String>, selected: Int, private val onSelect: (Int) -> Boolean) : LinearLayout(host) {
        private val items = ArrayList<TextView>()
        var selected = selected
            set(v) {
                field = v
                for ((i, t) in items.withIndex()) {
                    val on = i == v
                    if (flat) {
                        // Choix actif : pastille d'accent posée dans la surface.
                        t.background = if (on) GradientDrawable().apply { setColor(accent); cornerRadius = 10 * d } else null
                        t.setTextColor(if (on) Color.WHITE else Theme.ui)
                    } else {
                        t.setBackgroundColor(if (on) Theme.ui else Theme.bg)
                        t.setTextColor(if (on) Theme.bg else Theme.ui)
                    }
                    t.typeface = if (on) host.fonts.uiBold else host.fonts.ui
                }
            }

        init {
            background = box()
            clipToOutline = true
            if (flat) setPadding(dp(3), dp(3), dp(3), dp(3))
            // Liseuse : le contour est redessiné par-dessus les segments, sinon l'aplat du choix
            // actif le recouvre.
            else foreground = GradientDrawable().apply {
                setColor(Color.TRANSPARENT)
                setStroke(maxOf(1, dp(1)), Theme.ui)
                cornerRadius = 9 * d
            }
            val pad = maxOf(1, dp(1))
            for ((i, o) in options.withIndex()) {
                if (i > 0 && !flat) addView(View(host).apply { setBackgroundColor(Theme.ui) }, LayoutParams(pad, -1))
                val t = label(o, false, 13f).apply {
                    gravity = Gravity.CENTER
                    setOnClickListener { if (onSelect(i)) this@Segmented.selected = i }
                }
                items.add(t)
                addView(t, LayoutParams(0, -1, 1f))
            }
            this.selected = selected
        }
    }

    /** Pile au trait fin : remplie à hauteur de la charge, avec un éclair quand l'appareil est branché. */
    private inner class Battery(private val level: Int, private val charging: Boolean) : View(host) {
        private val p = Paint(Paint.ANTI_ALIAS_FLAG)
        private val r = RectF()
        private val bolt = android.graphics.Path()

        override fun onDraw(c: Canvas) {
            val s = maxOf(1f, 1.2f * d)
            val nub = 2.5f * d
            // Rouge sous 15 % sur smartphone ; toujours noir sur liseuse.
            val color = if (!Theme.eink && level <= 15 && !charging) Theme.tint(IconButton.CLOSE) else Theme.ui
            p.color = color
            p.style = Paint.Style.STROKE
            p.strokeWidth = s
            r.set(s / 2, s / 2, width - nub - s / 2, height - s / 2)
            c.drawRoundRect(r, 2.5f * d, 2.5f * d, p)
            p.style = Paint.Style.FILL
            c.drawRect(width - nub, height * 0.3f, width.toFloat(), height * 0.7f, p)
            val pad = s + 1.5f * d
            val inner = r.width() - 2 * pad + s
            c.drawRect(r.left + pad - s / 2, r.top + pad - s / 2, r.left + pad - s / 2 + inner * level / 100f, r.bottom - pad + s / 2, p)
            if (charging) {
                // Éclair évidé au centre, cerné pour rester lisible sur le plein comme sur le vide.
                val cx = r.centerX()
                val h = r.height()
                bolt.rewind()
                bolt.moveTo(cx + h * 0.12f, r.top + h * 0.08f); bolt.lineTo(cx - h * 0.3f, r.top + h * 0.56f)
                bolt.lineTo(cx, r.top + h * 0.56f); bolt.lineTo(cx - h * 0.12f, r.top + h * 0.92f)
                bolt.lineTo(cx + h * 0.3f, r.top + h * 0.44f); bolt.lineTo(cx, r.top + h * 0.44f); bolt.close()
                p.color = Theme.bg
                p.style = Paint.Style.FILL_AND_STROKE
                p.strokeWidth = 2.2f * d
                c.drawPath(bolt, p)
                p.color = color
                p.style = Paint.Style.FILL
                c.drawPath(bolt, p)
            }
        }
    }

    /** Bascule marche / arrêt, dessinée au trait : pleine quand elle est active. */
    private inner class Switch(on: Boolean, private val onChange: (Boolean) -> Unit) : View(host) {
        private val p = Paint(Paint.ANTI_ALIAS_FLAG)
        private val r = RectF()
        var on = on
            set(v) { field = v; invalidate() }

        init {
            setOnClickListener {
                this.on = !this.on
                onChange(this.on)
            }
        }

        override fun onMeasure(w: Int, h: Int) = setMeasuredDimension(dp(54), dp(30))

        override fun onDraw(c: Canvas) {
            if (flat) {
                // Smartphone : piste pleine (accent quand active), pastille blanche.
                r.set(0f, 0f, width.toFloat(), height.toFloat())
                val rad = r.height() / 2
                p.style = Paint.Style.FILL
                p.color = if (on) accent else Color.rgb(0xE2, 0xCE, 0xA6)
                c.drawRoundRect(r, rad, rad, p)
                p.color = Color.WHITE
                c.drawCircle(if (on) r.right - rad else r.left + rad, r.centerY(), rad - 3 * d, p)
                return
            }
            val s = maxOf(1f, 1.5f * d)
            r.set(s, s, width - s, height - s)
            val rad = r.height() / 2
            p.color = Theme.ui
            p.strokeWidth = s
            p.style = if (on) Paint.Style.FILL_AND_STROKE else Paint.Style.STROKE
            c.drawRoundRect(r, rad, rad, p)
            val knob = rad - 4 * d
            val cx = if (on) r.right - rad else r.left + rad
            p.style = Paint.Style.FILL
            p.color = if (on) Theme.bg else Theme.ui
            c.drawCircle(cx, r.centerY(), knob, p)
        }
    }

    // ---------------------------------------------------------------- contenu

    private fun build() {
        panel.removeAllViews()
        val book = reader.book

        // Ni titre ni bouton de fermeture : un tap en dehors de la feuille la referme.
        // Trois onglets (texte, traduction, page) : tout tient sans faire défiler la feuille.
        val text = column()
        val translation = column()
        val page = column()
        tabs(listOf(IconButton.SIZE to "Texte", IconButton.GLOBE to "Traduction", IconButton.TURN to "Page"),
            listOf(text, translation, page))

        col = text
        col.addView(View(host), LinearLayout.LayoutParams(-1, dp(14)))

        // Première ligne : la police, sa taille, et la mise en forme de l'éditeur (lettres, vers,
        // épigraphes…) ; les six autres réglages suivent, deux rangées de trois.
        val fonts = host.fonts
        lateinit var fontName: TextView
        fun choose(f: Fonts.Family) {
            if (f === fonts.family) return
            Prefs.font = f.id
            Prefs.save()
            fonts.select(f.id)
            fontName.text = fonts.family.label
            fontName.typeface = fonts.regular
            reader.restyle()
        }
        val font = select(fonts.family.label, 14f) {
            val list = fonts.families
            AlertDialog.Builder(host).setItems(list.map { it.label }.toTypedArray()) { _, i -> choose(list[i]) }.show()
        }
        font.setPadding(dp(10), 0, dp(4), 0)
        fontName = font.getChildAt(0) as TextView
        fontName.typeface = fonts.regular        // le nom est écrit dans la police elle-même
        (font.getChildAt(1).layoutParams as LinearLayout.LayoutParams).leftMargin = dp(2)
        // La bascule, précédée d'une ligne qui dit ce qu'elle active ; un toucher sur le texte la bascule aussi.
        val faithfulSwitch = Switch(Prefs.faithful) { on ->
            Prefs.faithful = on
            Prefs.save()
            reader.restyle()
        }
        val faithful = LinearLayout(host)
        faithful.gravity = Gravity.CENTER_VERTICAL
        faithful.addView(label("Activer", false, 13f),
            LinearLayout.LayoutParams(0, -2, 1f))
        faithful.addView(faithfulSwitch, LinearLayout.LayoutParams(-2, -2).apply { leftMargin = dp(6) })
        faithful.setOnClickListener { faithfulSwitch.performClick() }
        grid(
            listOf(
                cell("Police", font, IconButton.EYE) {
                    // Comparaison : le paragraphe de la page ouverte, dans toutes les polices.
                    host.showCompare(FontCompare(host, reader.sample(), reader.book?.lang ?: "", reader.topInset) { choose(it) })
                },
                stepper(IconButton.SIZE, "Taille", { Prefs.fontSize }, { Prefs.fontSize = it }, 1, 10, 40) { "$it" },
                cell("Fidèle au livre", faithful),
                stepper(IconButton.LEADING, "Interligne", { Prefs.lineSpacing }, { Prefs.lineSpacing = it }, 5, 70, 200) {
                    "${it / 100},${(it % 100).toString().padStart(2, '0')}"
                },
                stepper(IconButton.MARGINS, "Marges", { Prefs.margin }, { Prefs.margin = it }, 1, 2, 72) { "$it" },
                // 0 = police d'origine ; chaque pas épaissit le trait de 0,2 % du corps.
                stepper(IconButton.WEIGHT, "Graisse", { Prefs.weight }, { Prefs.weight = it }, 1, 0, 20) { "$it" },
                // Blanc entre deux paragraphes, en dixièmes de ligne.
                stepper(IconButton.PARAGRAPH, "Paragraphes", { Prefs.paraGap }, { Prefs.paraGap = it }, 1, 0, 20) { tenths(it) },
                // Alinéa, en dixièmes de cadratin : 0 le supprime.
                stepper(IconButton.INDENT, "Alinéa", { Prefs.indent }, { Prefs.indent = it }, 1, 0, 30) { tenths(it) },
                stepper(IconButton.WIDTH, "Largeur", { Prefs.stretch }, { Prefs.stretch = it }, 1, 90, 120) { "$it %" },
            )
        )
        col.addView(View(host), LinearLayout.LayoutParams(-1, dp(4)))

        // --- Traduction : moteur, langue et clé. L'activation se fait par l'icône du pied de page.
        col = translation
        section(-1, "Traduction complète")
        // Moteur : choix libre, même quand une clé DeepL est enregistrée.
        lateinit var engine: Segmented
        engine = Segmented(arrayOf("DeepL", "Hors-ligne"), if (Prefs.engine == 1 || Prefs.deeplKey.isBlank()) 1 else 0) { i ->
            if (i == 0 && Prefs.deeplKey.isBlank()) {
                askKey { if (Prefs.deeplKey.isNotBlank()) { setEngine(0); engine.selected = 0 } }
                false
            } else {
                setEngine(i)
                true
            }
        }
        lateinit var languageName: TextView
        val language = select(Translator.label(Prefs.target), 14f) {
            AlertDialog.Builder(host).setItems(Translator.LABELS) { _, i ->
                if (Prefs.target != Translator.LANGS[i]) {
                    Prefs.target = Translator.LANGS[i]
                    Prefs.save()
                    languageName.text = Translator.label(Prefs.target)
                    reader.translationChanged(true)
                }
            }.show()
        }
        languageName = language.getChildAt(0) as TextView
        val key = FrameLayout(host).apply {
            val icon = IconButton(host, IconButton.KEY, 30, 20)
            // Clé enregistrée : pavé plein (accent sur smartphone, noir sur liseuse).
            fun mark(has: Boolean) {
                background = box(active = has)
                if (flat) icon.tint = if (has) Color.WHITE else soft else icon.inverted = has
            }
            mark(Prefs.deeplKey.isNotBlank())
            addView(icon, LayoutParams(-2, -2, Gravity.CENTER))
            setOnClickListener {
                askKey {
                    val has = Prefs.deeplKey.isNotBlank()
                    mark(has)
                    if (!has) engine.selected = 1
                    reader.translationChanged(true)
                }
            }
        }
        val row = LinearLayout(host)
        row.addView(engine, LinearLayout.LayoutParams(0, -1, 1f))
        row.addView(language, LinearLayout.LayoutParams(-2, -1).apply { leftMargin = dp(10) })
        row.addView(key, LinearLayout.LayoutParams(dp(44), -1).apply { leftMargin = dp(10) })
        col.addView(row, LinearLayout.LayoutParams(-1, dp(44)))
        words()

        // --- Page : animation, chaleur du soir, synchronisation
        col = page
        val paceLabel = label("", true, 13f)
        section(IconButton.TURN, "Animation de page", paceLabel)
        // Curseur continu : de très douce (à gauche) à ultra, puis « sans animation » tout à droite.
        fun paceText(v: Int) = when {
            v >= 100 -> "Sans"
            v >= 95 -> "Ultra"
            v >= 86 -> "Rapide"
            v >= 70 -> "Normale"
            v >= 30 -> "Douce"
            else -> "Très douce"
        } + if (v < 100) "  ·  ${Math.round(if (Theme.eink) Prefs.wipeMs else Prefs.slideMs)} ms" else ""
        paceLabel.text = paceText(Prefs.pace)
        val tc = if (flat) accent else Theme.tint(IconButton.TURN)
        val pace = PageSlider(host)
        // Un cran = 10 ms, du plus lent au plus vif ; le dernier cran coupe l'animation.
        val slow = if (Theme.eink) 400 else 300
        val fast = if (Theme.eink) 50 else 100
        val steps = (slow - fast) / 10
        pace.max = steps + 1
        pace.progress = if (Prefs.pace >= 100) steps + 1 else (slow - Math.round(if (Theme.eink) Prefs.wipeMs else Prefs.slideMs)) / 10
        pace.tint = tc
        pace.pad = 12 * d
        pace.onChange = { v, _ ->
            Prefs.pace = if (v > steps) 100 else Math.round(v * 10f / (slow - fast) * 99f)
            paceLabel.text = paceText(Prefs.pace)
        }
        pace.onStop = { Prefs.save() }
        col.addView(pace, LinearLayout.LayoutParams(-1, -2))
        // Zones de toucher : Bioread (seul le haut du tiers gauche recule) ou classique (tout le
        // tiers gauche recule, tout le tiers droit avance) ; le centre ouvre toujours les options.
        val zones = Segmented(arrayOf("Bioread", "Gauche / droite"), Prefs.pageZones) { i ->
            Prefs.pageZones = i
            Prefs.save()
            true
        }
        col.addView(label("Tourner la page au toucher", false, 13f).apply { setTextColor(soft) },
            LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(8) })
        col.addView(zones, LinearLayout.LayoutParams(-1, dp(44)).apply { topMargin = dp(5) })

        // --- Chaleur du soir (smartphone) : l'écran jaunit à l'approche du coucher du soleil.
        if (!Theme.eink) {
            // Curseur : force maximale atteinte la nuit. Le déclenchement est automatique,
            // calé sur le coucher et le lever du soleil du jour.
            val amount = label("${Prefs.warm} %", true, 13f)
            section(IconButton.MOON, "Chaleur du soir", amount)
            val status = label(Warm.status(), false, 12f)
            val c = if (flat) accent else Theme.tint(IconButton.MOON)
            val bar = PageSlider(host)
            bar.max = 100
            bar.progress = Prefs.warm
            bar.tint = c
            bar.pad = 12 * d
            bar.onChange = { v, _ ->
                Prefs.warm = v
                amount.text = "$v %"
                Warm.preview()   // aperçu à pleine force pendant le réglage, même en plein jour
                host.root.invalidate()
            }
            bar.onStop = {
                Prefs.save()
                status.text = Warm.status()
            }
            col.addView(bar, LinearLayout.LayoutParams(-1, -2))
            col.addView(status)
        }
        sync()
        col = panel
    }

    private fun column() = LinearLayout(host).apply { orientation = LinearLayout.VERTICAL }

    /**
     * Barre d'onglets (icône et nom, filet épais sous l'onglet actif) et leurs contenus,
     * superposés : les onglets cachés restent mesurés, la feuille garde la hauteur du plus
     * haut et ne saute pas d'un onglet à l'autre. Le dernier onglet ouvert est retenu.
     */
    private fun tabs(names: List<Pair<Int, String>>, pages: List<View>) {
        val bar = LinearLayout(host)
        val marks = ArrayList<View>()
        val titles = ArrayList<TextView>()
        val icons = ArrayList<IconButton>()
        fun show(k: Int) {
            tab = k
            for (i in pages.indices) {
                val on = i == k
                pages[i].visibility = if (on) View.VISIBLE else View.INVISIBLE
                marks[i].visibility = if (on) View.VISIBLE else View.INVISIBLE
                titles[i].typeface = if (on) host.fonts.uiBold else host.fonts.ui
                if (flat) {
                    titles[i].setTextColor(if (on) Theme.ui else soft)
                    icons[i].tint = if (on) accent else soft
                }
            }
        }
        for ((i, n) in names.withIndex()) {
            val item = LinearLayout(host)
            item.orientation = LinearLayout.VERTICAL
            val head = LinearLayout(host)
            head.gravity = Gravity.CENTER
            val ic = IconButton(host, n.first, 24, 20)
            icons.add(ic)
            head.addView(ic)
            val t = label(n.second, false, 14f)
            titles.add(t)
            head.addView(t, LinearLayout.LayoutParams(-2, -2).apply { leftMargin = dp(6) })
            item.addView(head, LinearLayout.LayoutParams(-1, dp(44)))
            val mark = line(3, accent)
            marks.add(mark)
            item.addView(mark, LinearLayout.LayoutParams(-1, dp(3)))
            item.setOnClickListener { show(i) }
            bar.addView(item, LinearLayout.LayoutParams(0, -2, 1f))
        }
        panel.addView(bar, LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(6) })
        panel.addView(line(1), LinearLayout.LayoutParams(-1, maxOf(1, dp(1))))
        val stack = FrameLayout(host)
        for (p in pages) stack.addView(p, FrameLayout.LayoutParams(-1, -2))
        panel.addView(stack, LinearLayout.LayoutParams(-1, -2))
        show(tab.coerceIn(0, pages.size - 1))
    }

    companion object {
        private var tab = 0   // onglet ouvert, retenu d'une ouverture des options à l'autre
    }

    /**
     * Synchronisation de la position de lecture entre appareils (voir [KoSync]) : une boîte qui
     * dit l'état du compte ; un toucher ouvre sa saisie.
     */
    private fun sync() {
        section(IconButton.SYNC, "Synchronisation")
        fun state() = if (KoSync.configured) "${Prefs.syncUser}  ·  ${Prefs.syncServer.substringAfter("://")}" else "Position de lecture : non synchronisée"
        lateinit var name: TextView
        val box = select(state(), 14f) {
            val server = field(Prefs.syncServer.ifEmpty { KoSync.DEFAULT_SERVER }, "Serveur", InputType.TYPE_TEXT_VARIATION_URI)
            val user = field(Prefs.syncUser, "Identifiant", InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS)
            val pass = field("", "Mot de passe", InputType.TYPE_TEXT_VARIATION_PASSWORD)
            val form = LinearLayout(host).apply {
                orientation = LinearLayout.VERTICAL
                setPadding(dp(20), dp(8), dp(20), 0)
                addView(server); addView(user); addView(pass)
            }
            fun submit(create: Boolean) {
                val u = user.text.toString().trim()
                val p = pass.text.toString()
                if (u.isEmpty() || p.isEmpty()) {
                    host.toast("Identifiant et mot de passe requis")
                    return
                }
                host.toast("Connexion…")
                KoSync.login(server.text.toString(), u, p, create) { error ->
                    host.toast(error ?: "Synchronisation activée")
                    name.text = state()
                }
            }
            val dialog = AlertDialog.Builder(host).setTitle("Synchronisation (KOReader ou Bioread)").setView(form)
                .setPositiveButton("Se connecter") { _, _ -> submit(false) }
                .setNeutralButton("Créer le compte") { _, _ -> submit(true) }
            if (KoSync.configured) dialog.setNegativeButton("Déconnecter") { _, _ ->
                KoSync.logout()
                name.text = state()
            } else dialog.setNegativeButton("Annuler", null)
            dialog.show()
        }
        name = box.getChildAt(0) as TextView
        col.addView(box, LinearLayout.LayoutParams(-1, dp(44)))
    }

    private fun field(value: String, what: String, type: Int) = EditText(host).apply {
        setText(value)
        hint = what
        inputType = InputType.TYPE_CLASS_TEXT or type
        setSingleLine()
    }

    /**
     * Traduction sous les mots difficiles (livres anglais) : une bascule, et le vocabulaire du
     * lecteur sur un curseur, de 3 000 à 30 000 mots connus (échelle logarithmique). Sous le
     * curseur, le nombre de mots du chapitre ouvert qui seront traduits à ce réglage.
     */
    private fun words() {
        // Deuxième réglage de l'onglet, sous son propre titre : la bascule, le niveau, le curseur.
        section(-1, "Traduction des mots difficiles", top = 26)
        val head = LinearLayout(host)
        head.gravity = Gravity.CENTER_VERTICAL
        head.setPadding(0, dp(2), 0, dp(4))
        val level = label("", false, 14f)
        head.addView(level, LinearLayout.LayoutParams(0, -2, 1f))
        val bar = PageSlider(host)
        var levelText = ""
        fun visible(on: Boolean) {
            bar.visibility = if (on) VISIBLE else GONE
            level.text = if (on) levelText else "Désactivée"
            level.setTextColor(if (on) Theme.ui else soft)
        }
        head.addView(Switch(Prefs.wordwise) { on ->
            Prefs.wordwise = on
            Prefs.save()
            visible(on)
            if (on && reader.book != null && !reader.glossable()) host.toast("Pour les livres en anglais, traduits en français")
            reader.reflow()   // l'interligne change
        }, LinearLayout.LayoutParams(-2, -2).apply { leftMargin = dp(12) })
        col.addView(head)

        val min = WordWise.MIN.toDouble()
        val span = Math.log10(WordWise.MAX / min)
        fun levelOf(v: Int) = (Math.round(min * Math.pow(10.0, span * v / 100) / 500) * 500).toInt()
        fun show(n: Int) {
            levelText = "${String.format("%,d", n).replace(',', ' ')} mots connus – ${WordWise.cefr(n)}"
            if (Prefs.wordwise) level.text = levelText
        }
        bar.max = 100
        bar.progress = Math.round(Math.log10(Prefs.wwLevel / min) / span * 100).toInt().coerceIn(0, 100)
        bar.tint = if (flat) accent else Theme.tint(IconButton.GLOBE)
        bar.pad = 12 * d
        bar.onChange = { v, _ ->
            Prefs.wwLevel = levelOf(v)
            show(Prefs.wwLevel)
        }
        bar.onStop = {
            Prefs.save()
            reader.glossChanged()
        }
        col.addView(bar, LinearLayout.LayoutParams(-1, -2))
        show(Prefs.wwLevel)
        visible(Prefs.wordwise)
    }

    private fun setEngine(i: Int) {
        if (Prefs.engine == i) return
        Prefs.engine = i
        Prefs.save()
        reader.translationChanged(true)   // les pages déjà traduites sont refaites avec le nouveau moteur
    }

    private fun askKey(done: () -> Unit) {
        val input = EditText(host).apply {
            setText(Prefs.deeplKey)
            hint = "Clé API DeepL"
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS
            setSingleLine()
        }
        val box = FrameLayout(host).apply { setPadding(dp(20), dp(8), dp(20), 0); addView(input) }
        AlertDialog.Builder(host).setTitle("Clé API DeepL").setView(box)
            .setPositiveButton("OK") { _, _ ->
                Prefs.deeplKey = input.text.toString().trim()
                Prefs.save()
                done()
            }
            .setNegativeButton("Annuler", null).show()
    }
}

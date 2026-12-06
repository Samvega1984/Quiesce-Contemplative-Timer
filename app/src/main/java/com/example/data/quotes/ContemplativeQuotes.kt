package com.example.data.quotes

import com.example.data.stats.CalendarDay

enum class QuoteTradition(
    val id: String,
    val displayName: String,
    val shortName: String,
    val subtitle: String,
) {
    EARLY_BUDDHIST(
        id = "early_buddhist",
        displayName = "Buddhism · Pali & Theravada",
        shortName = "Theravada",
        subtitle = "Pali Canon suttas and forest meditation teachers",
    ),
    ZEN_MAHAYANA(
        id = "zen_mahayana",
        displayName = "Zen & Mahayana",
        shortName = "Zen",
        subtitle = "Chan and Zen masters, and Mahayana sutras",
    ),
    CHRISTIAN(
        id = "christian",
        displayName = "Christian Contemplative",
        shortName = "Christian",
        subtitle = "Psalms, Desert Fathers, and mystics of silence",
    ),
    HINDU_YOGA(
        id = "hindu_yoga",
        displayName = "Hindu · Yoga & Vedanta",
        shortName = "Hindu & Yoga",
        subtitle = "Upanishads, Bhagavad Gita, Patanjali, and Advaita",
    ),
    ISLAMIC_SUFI(
        id = "islamic_sufi",
        displayName = "Islamic & Sufi",
        shortName = "Islamic & Sufi",
        subtitle = "Remembrance (dhikr), tranquility, and Sufi sages",
    ),
    JEWISH(
        id = "jewish",
        displayName = "Jewish Contemplative",
        shortName = "Jewish",
        subtitle = "Psalms, Pirkei Avot, and Hasidic stillness",
    ),
    TAOIST(
        id = "taoist",
        displayName = "Taoist",
        shortName = "Taoist",
        subtitle = "Tao Te Ching, Zhuangzi, and Inward Training",
    ),
    SECULAR(
        id = "secular",
        displayName = "Secular & Philosophical",
        shortName = "Secular",
        subtitle = "Stoic, literary, and non-religious reflections",
    ),
    ALL(
        id = "all",
        displayName = "All Traditions",
        shortName = "All Traditions",
        subtitle = "A balanced stream across every tradition",
    ),
    NONE(
        id = "none",
        displayName = "No Quotes",
        shortName = "No Quotes",
        subtitle = "Keep the timer screen and widgets quote-free",
    );

    companion object {
        val selectableTraditions: List<QuoteTradition> = listOf(
            EARLY_BUDDHIST,
            ZEN_MAHAYANA,
            CHRISTIAN,
            HINDU_YOGA,
            ISLAMIC_SUFI,
            JEWISH,
            TAOIST,
            SECULAR,
        )

        fun fromId(id: String?): QuoteTradition {
            return entries.firstOrNull { it.id == id } ?: EARLY_BUDDHIST
        }

        fun normalizeSelection(traditions: Collection<QuoteTradition>): Set<QuoteTradition> {
            if (traditions.isEmpty()) return emptySet()
            if (ALL in traditions) return selectableTraditions.toSet()
            return selectableTraditions.filter { it in traditions }.toSet()
        }

        fun encodeSelection(traditions: Collection<QuoteTradition>): String {
            val normalized = normalizeSelection(traditions)
            return selectableTraditions
                .filter { it in normalized }
                .joinToString(",") { it.id }
        }

        fun decodeSelection(encoded: String): Set<QuoteTradition> {
            if (encoded.isBlank()) return emptySet()
            val parsed = encoded.split(",")
                .mapNotNull { token ->
                    val trimmed = token.trim()
                    entries.firstOrNull { it.id == trimmed }
                }
            return normalizeSelection(parsed)
        }
    }
}

object ContemplativeQuotes {

    val zenAndMahayana: List<ContemplativeQuote> = listOf(
        ContemplativeQuote(
            text = "To study the Way is to study the self. To study the self is to forget the self.",
            source = "Dogen Zenji · Shobogenzo",
        ),
        ContemplativeQuote(
            text = "In the beginner’s mind there are many possibilities; in the expert’s mind there are few.",
            source = "Shunryu Suzuki",
        ),
        ContemplativeQuote(
            text = "The Great Way is not difficult for those who have no preferences.",
            source = "Seng-ts’an · Xinxin Ming",
        ),
        ContemplativeQuote(
            text = "Sitting quietly, doing nothing, spring comes, and the grass grows by itself.",
            source = "Zenrin Kushu",
        ),
        ContemplativeQuote(
            text = "Breath is the bridge which connects life to consciousness, which unites your body to your thoughts.",
            source = "Thich Nhat Hanh",
        ),
        ContemplativeQuote(
            text = "Leave your front door and your back door open. Let thoughts come and go. Just don’t serve them tea.",
            source = "Shunryu Suzuki",
        ),
        ContemplativeQuote(
            text = "When you realize nothing is lacking, the whole world belongs to you.",
            source = "Hui-neng · Platform Sutra",
        ),
        ContemplativeQuote(
            text = "Simply sit upright, breathe gently, and let the myriad things rest in their own place.",
            source = "Dogen Zenji · Fukanzazengi",
        ),
        ContemplativeQuote(
            text = "All conditioned things are like a dream, an illusion, a bubble, a shadow, like dew or a flash of lightning; thus we shall perceive them.",
            source = "Diamond Sutra",
        ),
        ContemplativeQuote(
            text = "Where can one find enough leather to cover the entire earth? Yet with leather on the soles of one’s shoes, it is as if the whole earth were covered.",
            source = "Shantideva · Bodhicaryavatara",
        ),
        ContemplativeQuote(
            text = "Do not seek the truth; only cease to cherish opinions.",
            source = "Seng-ts’an · Xinxin Ming",
        ),
        ContemplativeQuote(
            text = "If you do not hold on to thoughts, they naturally dissolve without a trace, leaving the unborn mind clear and bright.",
            source = "Bankei Yotaku",
        ),
        ContemplativeQuote(
            text = "Walk as if you are kissing the Earth with your feet.",
            source = "Thich Nhat Hanh",
        ),
        ContemplativeQuote(
            text = "The mind is like a mirror: it welcomes what comes and does not chase what departs.",
            source = "Huang Po",
        ),
        ContemplativeQuote(
            text = "When sitting, just sit. When walking, just walk. Above all, do not wobble.",
            source = "Yunmen Wenyan",
        ),
        ContemplativeQuote(
            text = "With no hindrance in the mind, there is no fear; far beyond inverted views, one dwells in peace.",
            source = "Heart Sutra",
        ),
        ContemplativeQuote(
            text = "Too lazy to be ambitious, I let the world take care of itself. Ten days’ worth of rice in my bag; a bundle of twigs by the fireplace.",
            source = "Ryokan",
        ),
        ContemplativeQuote(
            text = "Open the hand of thought, and let each moment arrive on its own terms.",
            source = "Kosho Uchiyama",
        ),
    )

    val christianContemplative: List<ContemplativeQuote> = listOf(
        ContemplativeQuote(
            text = "Be still, and know that I am God.",
            source = "Psalm 46:10",
        ),
        ContemplativeQuote(
            text = "For God alone my soul waits in silence; from him comes my salvation.",
            source = "Psalm 62:1",
        ),
        ContemplativeQuote(
            text = "Go, sit in your cell, and your cell will teach you everything.",
            source = "Abba Moses · Sayings of the Desert Fathers",
        ),
        ContemplativeQuote(
            text = "Nothing in all creation is so like God as stillness.",
            source = "Meister Eckhart",
        ),
        ContemplativeQuote(
            text = "Strike that thick cloud of unknowing with a sharp dart of longing love, and do not leave it for anything that happens.",
            source = "The Cloud of Unknowing",
        ),
        ContemplativeQuote(
            text = "Silence is the language God speaks, and everything else is a bad translation.",
            source = "Thomas Keating (after St. John of the Cross)",
        ),
        ContemplativeQuote(
            text = "All shall be well, and all shall be well, and all manner of thing shall be well.",
            source = "Julian of Norwich · Revelations of Divine Love",
        ),
        ContemplativeQuote(
            text = "Prayer is the quiet ascent of the mind to God, laying aside every passing image.",
            source = "Evagrius of Pontus",
        ),
        ContemplativeQuote(
            text = "The time of business does not differ from the time of prayer; in the noise and clatter of my kitchen, I possess God in as great tranquility as if I were upon my knees.",
            source = "Brother Lawrence · The Practice of the Presence of God",
        ),
        ContemplativeQuote(
            text = "Do not look for God in distant places; enter into the quiet chamber of your own heart.",
            source = "St. Teresa of Ávila",
        ),
        ContemplativeQuote(
            text = "Silence is the mystery of the age to come, whereas words are the instruments of this world.",
            source = "St. Isaac of Nineveh",
        ),
        ContemplativeQuote(
            text = "Contemplation is the highest expression of our intellectual and spiritual life. It is that life itself, fully awake, fully active, fully aware that it is alive.",
            source = "Thomas Merton · New Seeds of Contemplation",
        ),
        ContemplativeQuote(
            text = "Be patient with everyone, but above all with yourself. Begin again each time your attention wanders.",
            source = "St. Francis de Sales",
        ),
        ContemplativeQuote(
            text = "Let nothing disturb you, let nothing frighten you; all things are passing away. Patience obtains everything.",
            source = "St. Teresa of Ávila",
        ),
        ContemplativeQuote(
            text = "Return within yourself; in the inward person dwells truth.",
            source = "St. Augustine · De Vera Religione",
        ),
        ContemplativeQuote(
            text = "Love silence above all things, for it brings you near to the fruit that tongue cannot express.",
            source = "St. Isaac of Nineveh",
        ),
        ContemplativeQuote(
            text = "In returning and rest you shall be saved; in quietness and in trust shall be your strength.",
            source = "Isaiah 30:15",
        ),
        ContemplativeQuote(
            text = "When the mind grows quiet and ceases to grasp at thoughts, the heart begins to listen.",
            source = "Abba Poemen · Sayings of the Desert Fathers",
        ),
    )

    val hinduAndYoga: List<ContemplativeQuote> = listOf(
        ContemplativeQuote(
            text = "Yoga is the stilling of the fluctuations of the mind.",
            source = "Patanjali · Yoga Sutras 1.2",
        ),
        ContemplativeQuote(
            text = "As a lamp in a windless place does not flicker, so is the disciplined mind of one absorbed in meditation.",
            source = "Bhagavad Gita 6.19",
        ),
        ContemplativeQuote(
            text = "Wherever the restless and unsteady mind wanders, gently bring it back under the quiet steadiness of the Self.",
            source = "Bhagavad Gita 6.26",
        ),
        ContemplativeQuote(
            text = "Steadfast in equanimity, abandon attachment, remaining even-minded in success and failure. Evenness of mind is called yoga.",
            source = "Bhagavad Gita 2.48",
        ),
        ContemplativeQuote(
            text = "Practice becomes firmly grounded when cultivated continuously, over a long time, and with reverence.",
            source = "Patanjali · Yoga Sutras 1.14",
        ),
        ContemplativeQuote(
            text = "By cultivating friendliness toward the happy, compassion for the suffering, joy for the virtuous, and equanimity toward the rest, the mind becomes serene.",
            source = "Patanjali · Yoga Sutras 1.33",
        ),
        ContemplativeQuote(
            text = "When the five senses and the mind are still, and reason itself rests in silence, that is the highest state.",
            source = "Katha Upanishad 2.3.10",
        ),
        ContemplativeQuote(
            text = "Silence is the true teaching. It is the unceasing eloquence of the heart.",
            source = "Ramana Maharshi",
        ),
        ContemplativeQuote(
            text = "Your own Self-realization is the greatest service you can render the world. Be still and know who you are.",
            source = "Ramana Maharshi",
        ),
        ContemplativeQuote(
            text = "Do not fight with your thoughts. Watch them quietly as clouds passing across the open sky of awareness.",
            source = "Nisargadatta Maharaj",
        ),
        ContemplativeQuote(
            text = "Calmness of mind is the natural state of being when you stop trying to force the moment to be other than it is.",
            source = "Nisargadatta Maharaj",
        ),
        ContemplativeQuote(
            text = "The mind is like a lake; when the ripples of thought subside, the clear depths become visible.",
            source = "Swami Vivekananda · Raja Yoga",
        ),
        ContemplativeQuote(
            text = "Stillness is not the absence of energy; it is the gathering of scattered awareness into one luminous point.",
            source = "Swami Vivekananda",
        ),
        ContemplativeQuote(
            text = "Within the lotus of the heart dwells a space as vast as the outer sky; enter there in quiet contemplation.",
            source = "Chandogya Upanishad 8.1.3",
        ),
        ContemplativeQuote(
            text = "Look within: the witness of all thoughts remains untouched by every passing storm.",
            source = "Adi Shankara · Vivekachudamani",
        ),
        ContemplativeQuote(
            text = "Hold the body steady, draw the senses gently inward, and let the breath move smoothly and effortlessly.",
            source = "Svetasvatara Upanishad 2.8",
        ),
        ContemplativeQuote(
            text = "Where is the need to wander far? Inside this very vessel are the seven seas and the quiet stars.",
            source = "Kabir",
        ),
        ContemplativeQuote(
            text = "Quiet the mind, and the whole universe becomes a temple.",
            source = "Swami Sivananda",
        ),
    )

    val islamicAndSufi: List<ContemplativeQuote> = listOf(
        ContemplativeQuote(
            text = "Verily, in the remembrance of God do hearts find rest.",
            source = "Qur’an 13:28",
        ),
        ContemplativeQuote(
            text = "Remember the name of your Lord and devote yourself to Him with wholehearted stillness.",
            source = "Qur’an 73:8",
        ),
        ContemplativeQuote(
            text = "Silence is the language of God; all else is poor translation. Sit quietly and listen.",
            source = "Jalal al-Din Rumi",
        ),
        ContemplativeQuote(
            text = "The quieter you become, the more you are able to hear.",
            source = "Jalal al-Din Rumi",
        ),
        ContemplativeQuote(
            text = "Your task is not to seek for peace elsewhere, but merely to notice all the barriers within yourself that you have built against it.",
            source = "Jalal al-Din Rumi",
        ),
        ContemplativeQuote(
            text = "Polish the mirror of the heart through silence and remembrance, until it reflects truth without distortion.",
            source = "Al-Ghazali · Ihya Ulum al-Din",
        ),
        ContemplativeQuote(
            text = "Know yourself, and you will know your Lord. The doorway to stillness lies within the vigilant heart.",
            source = "Al-Ghazali",
        ),
        ContemplativeQuote(
            text = "Nothing benefits the heart more than a quiet retreat in which it enters the realm of contemplation.",
            source = "Ibn Ata Allah · Al-Hikam",
        ),
        ContemplativeQuote(
            text = "Rest yourself from anxious planning; what is already arranged for you does not need your striving.",
            source = "Ibn Ata Allah · Al-Hikam",
        ),
        ContemplativeQuote(
            text = "Watch your breath, for every breath taken in heedfulness is a jewel of presence.",
            source = "Al-Qushayri · Al-Risala",
        ),
        ContemplativeQuote(
            text = "Be present in the moment that is given to you, for the seeker of truth is the child of the present instant.",
            source = "Al-Junayd of Baghdad",
        ),
        ContemplativeQuote(
            text = "When the heart is emptied of distraction and filled with quiet remembrance, tranquility settles like dew at dawn.",
            source = "Ibn Arabi",
        ),
        ContemplativeQuote(
            text = "O my Lord, the stars are shining and the eyes of people are closed; every seeker is alone with the Beloved, and here I sit in quiet presence.",
            source = "Rabia al-Adawiyya",
        ),
        ContemplativeQuote(
            text = "Stay close to anything that makes your heart calm, grateful, and awake.",
            source = "Hafiz of Shiraz",
        ),
        ContemplativeQuote(
            text = "Every inward and outward breath is a reminder to return gently to the One who sustains all life.",
            source = "Abu’l-Hasan al-Shadhili",
        ),
        ContemplativeQuote(
            text = "Let the restless mind grow still as clear water, and the hidden light within the heart will shine on its own.",
            source = "Farid ud-Din Attar",
        ),
    )

    val jewishContemplative: List<ContemplativeQuote> = listOf(
        ContemplativeQuote(
            text = "After the wind came an earthquake, and after the earthquake a fire; and after the fire, a still, small voice.",
            source = "1 Kings 19:12",
        ),
        ContemplativeQuote(
            text = "I have calmed and quieted my soul, like a weaned child resting with its mother; my soul within me is quiet.",
            source = "Psalm 131:2",
        ),
        ContemplativeQuote(
            text = "Be still before the Eternal and wait patiently.",
            source = "Psalm 37:7",
        ),
        ContemplativeQuote(
            text = "Commune with your own heart upon your bed, and be still.",
            source = "Psalm 4:5",
        ),
        ContemplativeQuote(
            text = "All my days I have grown up among the wise, and I have found nothing better for a person than silence.",
            source = "Shimon ben Gamliel · Pirkei Avot 1:17",
        ),
        ContemplativeQuote(
            text = "A fence for wisdom is silence.",
            source = "Rabbi Akiva · Pirkei Avot 3:13",
        ),
        ContemplativeQuote(
            text = "Who is wise? One who learns from every person. Who is strong? One who steadies their own impulse.",
            source = "Ben Zoma · Pirkei Avot 4:1",
        ),
        ContemplativeQuote(
            text = "Set aside a quiet time each day for solitary reflection, emptying the mind of worldly haste to hear the truth of your heart.",
            source = "Rabbi Nachman of Breslov · Likutey Moharan",
        ),
        ContemplativeQuote(
            text = "The entire world is a very narrow bridge; the essential thing is not to be afraid at all.",
            source = "Rabbi Nachman of Breslov",
        ),
        ContemplativeQuote(
            text = "Let every person know that wherever their thoughts rest, there they truly are.",
            source = "Baal Shem Tov",
        ),
        ContemplativeQuote(
            text = "To attain stillness of mind, withdraw briefly from outer noise and direct your undivided attention inward.",
            source = "Maimonides · Guide for the Perplexed",
        ),
        ContemplativeQuote(
            text = "Sabbath is not merely a day on the calendar; it is a sanctuary in time, a stillness we can enter with every quiet breath.",
            source = "Abraham Joshua Heschel",
        ),
        ContemplativeQuote(
            text = "Just to be is a blessing. Just to live is holy.",
            source = "Abraham Joshua Heschel",
        ),
        ContemplativeQuote(
            text = "Above all else, guard your heart, for everything you do flows from it.",
            source = "Proverbs 4:23",
        ),
        ContemplativeQuote(
            text = "Before you speak or act, pause in quiet awareness; silence gathers the scattered sparks of the soul.",
            source = "Rabbi Aryeh Kaplan · Jewish Meditation",
        ),
        ContemplativeQuote(
            text = "Quiet the storm of hurried thoughts, and you will discover a gentle clarity waiting beneath.",
            source = "Rabbi Kalonymus Kalman Shapira",
        ),
    )

    val taoist: List<ContemplativeQuote> = listOf(
        ContemplativeQuote(
            text = "Who can wait quietly while the mud settles? Who can remain still until the moment of right action arises?",
            source = "Laozi · Tao Te Ching 15",
        ),
        ContemplativeQuote(
            text = "Empty your mind of all clutter. Let your heart be at peace. Watch the turmoil of beings, yet contemplate their return.",
            source = "Laozi · Tao Te Ching 16",
        ),
        ContemplativeQuote(
            text = "Stillness is the master of restlessness.",
            source = "Laozi · Tao Te Ching 26",
        ),
        ContemplativeQuote(
            text = "In the pursuit of learning, every day something is added. In the practice of the Way, every day something is dropped.",
            source = "Laozi · Tao Te Ching 48",
        ),
        ContemplativeQuote(
            text = "Nature does not hurry, yet everything is accomplished.",
            source = "Laozi · Tao Te Ching",
        ),
        ContemplativeQuote(
            text = "Clear stillness brings harmony to the world.",
            source = "Laozi · Tao Te Ching 45",
        ),
        ContemplativeQuote(
            text = "To the mind that is still, the whole universe surrenders.",
            source = "Zhuangzi · Chuang Tzu",
        ),
        ContemplativeQuote(
            text = "Do not listen with your ears; listen with your mind. Better still, listen with your breath, for breath is empty and waits on all things.",
            source = "Zhuangzi · Fasting of the Mind",
        ),
        ContemplativeQuote(
            text = "Water that is still gives back a clear reflection. How much more so the quiet mind of the sage.",
            source = "Zhuangzi · Chuang Tzu",
        ),
        ContemplativeQuote(
            text = "Relax the limbs, quiet the intellect, release clinging to form, and sit in ease.",
            source = "Zhuangzi · Sitting and Forgetting",
        ),
        ContemplativeQuote(
            text = "When your body is aligned and your mind is tranquil, inner clarity naturally comes to dwell within you.",
            source = "Nei-yeh · Inward Training",
        ),
        ContemplativeQuote(
            text = "Do not push, do not pull; calm your thoughts and steady your breathing, and serenity will arrive of its own accord.",
            source = "Nei-yeh · Inward Training",
        ),
        ContemplativeQuote(
            text = "A tranquil heart within yields clear perception without; when the center is steady, nothing can shake it.",
            source = "Nei-yeh · Inward Training",
        ),
        ContemplativeQuote(
            text = "The softest thing in the world overcomes the hardest; effortless presence moves where force cannot.",
            source = "Laozi · Tao Te Ching 43",
        ),
        ContemplativeQuote(
            text = "Those who know do not rush to speak; those who sit quietly come to know.",
            source = "Laozi · Tao Te Ching 56",
        ),
        ContemplativeQuote(
            text = "Let go of grasping, and your days move with the unhurried rhythm of wind and water.",
            source = "Liezi",
        ),
    )

    val secular: List<ContemplativeQuote> = listOf(
        ContemplativeQuote(
            text = "Nowhere can a person find a quieter or more untroubled retreat than in their own mind.",
            source = "Marcus Aurelius · Meditations IV.3",
        ),
        ContemplativeQuote(
            text = "Look within. Within is the fountain of good, and it will ever bubble up, if you will ever dig.",
            source = "Marcus Aurelius · Meditations VII.59",
        ),
        ContemplativeQuote(
            text = "You have power over your mind—not outside events. Realize this, and you will find strength.",
            source = "Marcus Aurelius · Meditations",
        ),
        ContemplativeQuote(
            text = "If you are distressed by anything external, the pain is not due to the thing itself, but to your estimate of it; and this you have the power to revoke at any moment.",
            source = "Marcus Aurelius · Meditations VIII.47",
        ),
        ContemplativeQuote(
            text = "True happiness is to enjoy the present, without anxious dependence upon the future.",
            source = "Seneca · On the Happy Life",
        ),
        ContemplativeQuote(
            text = "We suffer more often in imagination than in reality. Return to what is actually here.",
            source = "Seneca · Letters to Lucilius",
        ),
        ContemplativeQuote(
            text = "Quiet the mind first; only a steady mind can see clearly what belongs to this moment.",
            source = "Epictetus · Discourses",
        ),
        ContemplativeQuote(
            text = "Between stimulus and response there is a space. In that space is our power to choose our response.",
            source = "Viktor E. Frankl",
        ),
        ContemplativeQuote(
            text = "You can’t stop the waves, but you can learn to surf.",
            source = "Jon Kabat-Zinn",
        ),
        ContemplativeQuote(
            text = "Mindfulness means paying attention in a particular way: on purpose, in the present moment, and nonjudgmentally.",
            source = "Jon Kabat-Zinn",
        ),
        ContemplativeQuote(
            text = "All of humanity’s problems stem from our inability to sit quietly in a room alone.",
            source = "Blaise Pascal · Pensées",
        ),
        ContemplativeQuote(
            text = "The faculty of voluntarily bringing back a wandering attention, over and over again, is the very root of judgment, character, and will.",
            source = "William James · Principles of Psychology",
        ),
        ContemplativeQuote(
            text = "We must learn to reawaken and keep ourselves awake, not by mechanical aids, but by an infinite expectation of the dawn.",
            source = "Henry David Thoreau · Walden",
        ),
        ContemplativeQuote(
            text = "Be patient toward all that is unsolved in your heart, and learn to love the quiet questions themselves.",
            source = "Rainer Maria Rilke · Letters to a Young Poet",
        ),
        ContemplativeQuote(
            text = "Adopt the pace of nature: her secret is patience.",
            source = "Ralph Waldo Emerson",
        ),
        ContemplativeQuote(
            text = "In the midst of winter, I found there was, within me, an invincible summer.",
            source = "Albert Camus",
        ),
        ContemplativeQuote(
            text = "Attention is the rarest and purest form of generosity.",
            source = "Simone Weil",
        ),
        ContemplativeQuote(
            text = "To pay attention, this is our endless and proper work.",
            source = "Mary Oliver",
        ),
        ContemplativeQuote(
            text = "The greatest thing in the world is to know how to belong to oneself.",
            source = "Michel de Montaigne · Essays",
        ),
        ContemplativeQuote(
            text = "Let the day’s hurry fall away for a few quiet minutes; clarity returns when the mind stops rushing.",
            source = "Secular Contemplative Practice",
        ),
    )

    private val traditionLists: List<List<ContemplativeQuote>> = listOf(
        PaliQuotes.all,
        zenAndMahayana,
        christianContemplative,
        hinduAndYoga,
        islamicAndSufi,
        jewishContemplative,
        taoist,
        secular,
    )

    private fun singleTraditionList(tradition: QuoteTradition): List<ContemplativeQuote> {
        return when (tradition) {
            QuoteTradition.EARLY_BUDDHIST -> PaliQuotes.all
            QuoteTradition.ZEN_MAHAYANA -> zenAndMahayana
            QuoteTradition.CHRISTIAN -> christianContemplative
            QuoteTradition.HINDU_YOGA -> hinduAndYoga
            QuoteTradition.ISLAMIC_SUFI -> islamicAndSufi
            QuoteTradition.JEWISH -> jewishContemplative
            QuoteTradition.TAOIST -> taoist
            QuoteTradition.SECULAR -> secular
            QuoteTradition.ALL -> allCombined
            QuoteTradition.NONE -> emptyList()
        }
    }

    private fun interleaveLists(lists: List<List<ContemplativeQuote>>): List<ContemplativeQuote> {
        val nonEmpty = lists.filter { it.isNotEmpty() }
        if (nonEmpty.isEmpty()) return emptyList()
        if (nonEmpty.size == 1) return nonEmpty.first()
        val maxLen = nonEmpty.maxOf { it.size }
        return buildList {
            for (i in 0 until maxLen) {
                for (list in nonEmpty) {
                    if (i < list.size) add(list[i])
                }
            }
        }
    }

    /**
     * Interleaved round-robin blend of all traditions so cycling day-by-day or tapping
     * "next quote" moves gracefully across traditions rather than clustering one at a time.
     */
    val allCombined: List<ContemplativeQuote> by lazy {
        interleaveLists(traditionLists)
    }

    fun quotesFor(tradition: QuoteTradition): List<ContemplativeQuote> {
        return singleTraditionList(tradition)
    }

    fun quotesFor(traditions: Set<QuoteTradition>): List<ContemplativeQuote> {
        val ordered = QuoteTradition.selectableTraditions.filter {
            it in QuoteTradition.normalizeSelection(traditions)
        }
        return when {
            ordered.isEmpty() -> emptyList()
            ordered.size == QuoteTradition.selectableTraditions.size -> allCombined
            ordered.size == 1 -> singleTraditionList(ordered.first())
            else -> interleaveLists(ordered.map { singleTraditionList(it) })
        }
    }

    fun indexForDay(
        tradition: QuoteTradition,
        day: CalendarDay = CalendarDay.today(),
        offset: Int = 0,
    ): Int = indexForList(quotesFor(tradition), day, offset)

    fun indexForDay(
        traditions: Set<QuoteTradition>,
        day: CalendarDay = CalendarDay.today(),
        offset: Int = 0,
    ): Int = indexForList(quotesFor(traditions), day, offset)

    private fun indexForList(
        list: List<ContemplativeQuote>,
        day: CalendarDay,
        offset: Int = 0,
    ): Int {
        if (list.isEmpty()) return 0
        val seed = (day.year * 372 + day.month * 31 + day.dayOfMonth)
        val base = ((seed % list.size) + list.size) % list.size
        return ((base + offset) % list.size + list.size) % list.size
    }

    fun quoteForDay(
        tradition: QuoteTradition,
        day: CalendarDay = CalendarDay.today(),
        offset: Int = 0,
    ): ContemplativeQuote? = quoteFromList(quotesFor(tradition), day, offset)

    fun quoteForDay(
        traditions: Set<QuoteTradition>,
        day: CalendarDay = CalendarDay.today(),
        offset: Int = 0,
    ): ContemplativeQuote? = quoteFromList(quotesFor(traditions), day, offset)

    private fun quoteFromList(
        list: List<ContemplativeQuote>,
        day: CalendarDay,
        offset: Int,
    ): ContemplativeQuote? {
        if (list.isEmpty()) return null
        return list[indexForList(list, day, offset)]
    }

    fun sampleQuote(tradition: QuoteTradition): ContemplativeQuote? {
        return when (tradition) {
            QuoteTradition.EARLY_BUDDHIST -> PaliQuotes.all.firstOrNull { it.source == "Ajahn Chah" } ?: PaliQuotes.all.first()
            QuoteTradition.ZEN_MAHAYANA -> zenAndMahayana.first()
            QuoteTradition.CHRISTIAN -> christianContemplative.first()
            QuoteTradition.HINDU_YOGA -> hinduAndYoga.first()
            QuoteTradition.ISLAMIC_SUFI -> islamicAndSufi.first()
            QuoteTradition.JEWISH -> jewishContemplative.first()
            QuoteTradition.TAOIST -> taoist.first()
            QuoteTradition.SECULAR -> secular.first()
            QuoteTradition.ALL -> allCombined.first()
            QuoteTradition.NONE -> null
        }
    }

    fun sampleQuote(traditions: Set<QuoteTradition>, offset: Int = 0): ContemplativeQuote? {
        val ordered = QuoteTradition.selectableTraditions.filter {
            it in QuoteTradition.normalizeSelection(traditions)
        }
        if (ordered.isEmpty()) return null
        if (ordered.size == 1 && offset == 0) {
            return sampleQuote(ordered.first())
        }
        val blended = quotesFor(ordered.toSet())
        if (blended.isEmpty()) return null
        val idx = ((offset % blended.size) + blended.size) % blended.size
        return blended[idx]
    }

    fun selectionTitle(traditions: Set<QuoteTradition>): String {
        val ordered = QuoteTradition.selectableTraditions.filter {
            it in QuoteTradition.normalizeSelection(traditions)
        }
        return when {
            ordered.isEmpty() -> QuoteTradition.NONE.displayName
            ordered.size == QuoteTradition.selectableTraditions.size -> QuoteTradition.ALL.displayName
            ordered.size == 1 -> ordered.first().displayName
            ordered.size <= 3 -> ordered.joinToString(" · ") { it.shortName }
            else -> "${ordered.take(2).joinToString(" · ") { it.shortName }} + ${ordered.size - 2} more"
        }
    }

    fun selectionSubtitle(traditions: Set<QuoteTradition>): String {
        val ordered = QuoteTradition.selectableTraditions.filter {
            it in QuoteTradition.normalizeSelection(traditions)
        }
        return when {
            ordered.isEmpty() -> QuoteTradition.NONE.subtitle
            ordered.size == QuoteTradition.selectableTraditions.size -> QuoteTradition.ALL.subtitle
            ordered.size == 1 -> ordered.first().subtitle
            else -> "Blending ${quotesFor(ordered.toSet()).size} quotes across ${ordered.size} selected traditions"
        }
    }
}

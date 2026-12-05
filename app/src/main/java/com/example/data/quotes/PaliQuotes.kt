package com.example.data.quotes

import com.example.data.stats.CalendarDay

data class ContemplativeQuote(
    val text: String,
    val source: String,
)

object PaliQuotes {

    val all: List<ContemplativeQuote> = listOf(
        // Early Buddhist Texts (Pali Canon)
        ContemplativeQuote(
            text = "Hard to check, swift, wandering wherever it likes: it is good to tame the mind. A tamed mind brings happiness.",
            source = "Dhammapada 35",
        ),
        ContemplativeQuote(
            text = "Do not pursue the past. Do not lose yourself in the future. Let one see with insight each presently arisen state.",
            source = "Bhaddekaratta Sutta · MN 131",
        ),
        ContemplativeQuote(
            text = "In the seen, there is only the seen; in the heard, only the heard; in the sensed, only the sensed.",
            source = "Bahiya Sutta · Ud 1.10",
        ),
        ContemplativeQuote(
            text = "Mind precedes all mental states. Mind is their chief; they are all mind-wrought.",
            source = "Dhammapada 1",
        ),
        ContemplativeQuote(
            text = "Drop by drop is the water pot filled. Likewise, the wise one, gathering little by little, fills oneself with good.",
            source = "Dhammapada 122",
        ),
        ContemplativeQuote(
            text = "Breathing in long, one discerns: ‘I am breathing in long.’ Breathing out long, one discerns: ‘I am breathing out long.’",
            source = "Satipatthana Sutta · MN 10",
        ),
        ContemplativeQuote(
            text = "Just as a solid rock is not shaken by the wind, even so the wise are not ruffled by praise or blame.",
            source = "Dhammapada 81",
        ),
        ContemplativeQuote(
            text = "Be islands unto yourselves, refuges unto yourselves; with the Dhamma as your island.",
            source = "Mahaparinibbana Sutta · DN 16",
        ),
        ContemplativeQuote(
            text = "Whatever has the nature of arising, all that has the nature of ceasing.",
            source = "Dhammacakkappavattana Sutta · SN 56.11",
        ),
        ContemplativeQuote(
            text = "Heedfulness is the path to the Deathless; heedlessness is the path to death.",
            source = "Dhammapada 21",
        ),
        ContemplativeQuote(
            text = "Better than a thousand hollow words is one word that brings peace.",
            source = "Dhammapada 100",
        ),
        ContemplativeQuote(
            text = "Calm is the body, calm is speech, calm is the mind of one who is rightly freed through knowing.",
            source = "Dhammapada 96",
        ),
        ContemplativeQuote(
            text = "Mindfulness is helpful everywhere.",
            source = "Aggi Sutta · SN 46.53",
        ),
        ContemplativeQuote(
            text = "Irrigators regulate the rivers; fletchers straighten the arrow shaft; carpenters shape the wood; the wise control themselves.",
            source = "Dhammapada 80",
        ),
        ContemplativeQuote(
            text = "Having seen the rise and fall of phenomena, one abides independent, clinging to nothing in the world.",
            source = "Satipatthana Sutta · MN 10",
        ),
        ContemplativeQuote(
            text = "Just as a mother would guard with her life her own child, so with a boundless heart should one cherish all living beings.",
            source = "Karaniya Metta Sutta · Snp 1.8",
        ),
        ContemplativeQuote(
            text = "When the rain pours down upon the mountain cave, seated inside, I meditate in cool stillness.",
            source = "Mahakassapa · Theragatha 18.1",
        ),
        ContemplativeQuote(
            text = "Let go of the front, let go of the back, let go of the middle. With mind released in every way, walk free.",
            source = "Dhammapada 348",
        ),
        ContemplativeQuote(
            text = "When one rests in clear awareness without grasping, the waters of the mind settle of their own accord.",
            source = "Buddhaghosa · Visuddhimagga",
        ),
        ContemplativeQuote(
            text = "Not by matted hair, nor by lineage, nor by birth does one become noble. In whom there is truth and stillness, that one is pure.",
            source = "Dhammapada 393",
        ),
        ContemplativeQuote(
            text = "There is no meditation for one without wisdom, and no wisdom for one who does not meditate. In whom are both, that one is close to peace.",
            source = "Dhammapada 372",
        ),
        ContemplativeQuote(
            text = "Seated at the foot of a tree, mindful of the body, one lets the breath grow subtle until the whole frame becomes tranquil.",
            source = "Anapanasati Sutta · MN 118",
        ),
        ContemplativeQuote(
            text = "When the mind is steadied, composed, and unperturbed, one sees things as they actually are.",
            source = "Samadhi Sutta · SN 22.5",
        ),
        ContemplativeQuote(
            text = "One thing, when developed and cultivated, leads to great peace: mindfulness immersed in the body.",
            source = "Kayagatasati Sutta · AN 1.575",
        ),
        ContemplativeQuote(
            text = "Like a deep lake, clear and undisturbed, so the wise grow serene upon hearing the truth.",
            source = "Dhammapada 82",
        ),
        ContemplativeQuote(
            text = "Watch the arising and passing of each breath as a gatekeeper watches who enters and leaves the city.",
            source = "Patisambhidamagga",
        ),
        ContemplativeQuote(
            text = "Like a lotus rising unstained above the water, abide untouched by the stirrings of the world.",
            source = "Punnaka · Sutta Nipata 5.3",
        ),
        ContemplativeQuote(
            text = "Free from yearning and free from sorrow, I sit with a cool, unburdened heart.",
            source = "Sumangalamata · Therigatha 2.3",
        ),

        // Theravada Forest & Insight Teachers
        ContemplativeQuote(
            text = "If you let go a little, you will have a little peace. If you let go a lot, you will have a lot of peace.",
            source = "Ajahn Chah",
        ),
        ContemplativeQuote(
            text = "Try to be mindful, and let things take their natural course. Then your mind will become still in any surroundings, like a clear forest pool.",
            source = "Ajahn Chah",
        ),
        ContemplativeQuote(
            text = "Peace is already within you; it is only obscured by the habit of chasing after thoughts.",
            source = "Ajahn Chah",
        ),
        ContemplativeQuote(
            text = "Do not try to become anything. Do not make yourself into anything. Just know what is happening right now.",
            source = "Ajahn Chah",
        ),
        ContemplativeQuote(
            text = "When mindfulness is steady and continuous, the heart naturally settles into bright, unwavering stillness.",
            source = "Ajahn Mun Bhuridatta",
        ),
        ContemplativeQuote(
            text = "Keep the mind anchored to the breath as a post anchors a calf; eventually it tires of pulling and lies down quietly.",
            source = "Ajahn Lee Dhammadharo",
        ),
        ContemplativeQuote(
            text = "The breath is the one friend that stays with you in every moment. Learn to make it comfortable, and the mind will gladly stay home.",
            source = "Ajahn Lee Dhammadharo",
        ),
        ContemplativeQuote(
            text = "Awareness does not fight with thoughts; it simply notices them arise and lets them dissolve back into silence.",
            source = "Ajahn Sumedho",
        ),
        ContemplativeQuote(
            text = "Right now, it is like this. Notice that simple truth, and the struggle drops away.",
            source = "Ajahn Sumedho",
        ),
        ContemplativeQuote(
            text = "Make peace with this moment. Kindness toward the present experience is the quickest door to stillness.",
            source = "Ajahn Brahm",
        ),
        ContemplativeQuote(
            text = "Let the breath breathe itself. Your only task is to be the quiet witness.",
            source = "Ajahn Brahm",
        ),
        ContemplativeQuote(
            text = "Note each rising and falling simply, without adding a story. Bare attention reveals the truth directly.",
            source = "Mahasi Sayadaw",
        ),
        ContemplativeQuote(
            text = "Do not meditate to force the mind to be quiet; meditate to know the mind as it is, with a relaxed and curious attitude.",
            source = "Sayadaw U Tejaniya",
        ),
        ContemplativeQuote(
            text = "Only a little effort is needed to know what is happening now; too much effort only creates tension.",
            source = "Sayadaw U Tejaniya",
        ),
        ContemplativeQuote(
            text = "The entire universe is contained in a single breath when you attend to it completely.",
            source = "Dipa Ma",
        ),
        ContemplativeQuote(
            text = "Keep your awareness steady right here in the body. Whatever comes and goes, let it come and go on its own.",
            source = "Upasika Kee Nanayon",
        ),
        ContemplativeQuote(
            text = "When there is no clinging to ‘me’ or ‘mine,’ even an ordinary breath is filled with cool peace.",
            source = "Buddhadasa Bhikkhu",
        ),
        ContemplativeQuote(
            text = "Firmness of mindfulness is built not by occasional intensity, but by returning gently again and again.",
            source = "Ledi Sayadaw",
        ),
        ContemplativeQuote(
            text = "Bare attention is the clear and single-minded awareness of what actually happens to us at the successive moments of perception.",
            source = "Nyanaponika Thera",
        ),
        ContemplativeQuote(
            text = "Mindfulness is not trying to get anywhere else. It is simply being fully present where you already are.",
            source = "Bhante Gunaratana",
        ),
        ContemplativeQuote(
            text = "Just keep coming back to the breath. Each return is not a failure; it is the training itself.",
            source = "Bhikkhu Bodhi",
        ),
        ContemplativeQuote(
            text = "Keep the mind in the present with every in-and-out breath; that alone is enough to awaken clarity.",
            source = "Webu Sayadaw",
        ),
    )

    fun indexForDay(day: CalendarDay = CalendarDay.today()): Int {
        val seed = (day.year * 372 + day.month * 31 + day.dayOfMonth)
        return ((seed % all.size) + all.size) % all.size
    }
}

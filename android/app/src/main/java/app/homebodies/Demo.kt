package app.homebodies

import org.json.JSONArray
import org.json.JSONObject

/**
 * Bundled sample data: the entire GUI stays browsable with zero network,
 * which is also the contract test that no feature silently needs the web.
 * Every person here is a full profile — photos, languages, approximate area —
 * with sample photos drawn from the small bundled pool (see [Photos]).
 */
object Demo {
    fun me() = JSONObject(
        """{"id":1,"username":"guest","display_name":"Rae","gender":"woman","age":28,
           "bio":"Kicking the tires offline — connect when you are back online.",
           "photos":["1","6"],"languages":["English"],"city":"Mill District",
           "settings":{"intent":"relationship","show_gender":"women",
                       "age_min":25,"age_max":38,"radius_km":50,
                       "interests":["bookshops","tea","vinyl"]}}"""
    )

    private const val CARDS_JSON = """
        [{"id":9001,"username":"nora_guest","display_name":"Nora","age":27,"gender":"woman",
          "intent":"relationship",
          "bio":"Bookshops, long walks, terrible puns. Swipe right if you have a favourite tea.",
          "distance_km":3,"liked_you":false,
          "interests":["bookshops","tea snobbery","pun crime","long walks"],
          "prompt_q":"Ideal Sunday, ranked first.",
          "prompt_a":"Bookshop at opening, second-hand novel, pot of oolong, zero emails.",
          "photos":["2","5","9","1"],"languages":["English","French"],
          "city":"Mill District"},
         {"id":9002,"username":"iris_guest","display_name":"Iris","age":31,"gender":"woman",
          "intent":"relationship",
          "bio":"Ceramicist. Two cats who run the house. Tea over coffee, always.",
          "distance_km":7,"liked_you":true,
          "interests":["pottery","two cats","slow mornings","farmers markets"],
          "prompt_q":"Most prized object at home.",
          "prompt_a":"A lopsided mug I made at nineteen. It leaks a little. So do I.",
          "photos":["3","7","4"],"languages":["English","Portuguese"],
          "city":"Riverfield"},
         {"id":9003,"username":"wren_guest","display_name":"Wren","age":26,"gender":"nonbinary",
          "intent":"casual",
          "bio":"Vinyl digging, thrift flips, and a strong opinion about cereal.",
          "distance_km":12,"liked_you":false,
          "interests":["vinyl","thrift flips","cereal truth","bootleg playlists"],
          "prompt_q":"Cereal opinion. Go.",
          "prompt_a":"Pour the milk first. I will not be taking questions at this time.",
          "photos":["5","8","10"],"languages":["English","ASL"],
          "city":"Old Market"},
         {"id":9004,"username":"maya_guest","display_name":"Maya","age":29,"gender":"woman",
          "intent":"friendship",
          "bio":"Weekend hikes, weekday novels. Looking for someone to ruin playlists with.",
          "distance_km":21,"liked_you":true,
          "interests":["sunrise hikes","library cards","playlist wars","bad humming"],
          "prompt_q":"Who ruins your playlists, and how?",
          "prompt_a":"Me, at 6am, on a ridge, humming a song that never existed.",
          "photos":["6","4","2","10"],"languages":["English","Spanish","German"],
          "city":"North Ridge"},
         {"id":9005,"username":"sana_guest","display_name":"Sana","age":27,"gender":"woman",
          "intent":"casual",
          "bio":"Cooks for a crowd, shops the Saturday market, in bed by ten.",
          "distance_km":4,"liked_you":false,
          "interests":["cooking","farmers markets","picnics","slow mornings"],
          "prompt_q":"The meal you make to impress.",
          "prompt_a":"Whatever the market had too much of, roasted until it forgives me.",
          "photos":["8","2"],"languages":["English","Arabic"],
          "city":"Mill District"},
         {"id":9006,"username":"thea_guest","display_name":"Thea","age":34,"gender":"woman",
          "intent":"relationship",
          "bio":"Gallery afternoons, dog-eared novels, one good lamp per room.",
          "distance_km":14,"liked_you":false,
          "interests":["art","bookshops","gallery afternoons","one good lamp"],
          "prompt_q":"A small thing you love.",
          "prompt_a":"The quiet click of a gallery before anyone else arrives.",
          "photos":["9","3","1"],"languages":["English","Italian"],
          "city":"Old Market"},
         {"id":9007,"username":"juno_guest","display_name":"Juno","age":41,"gender":"woman",
          "intent":"casual",
          "bio":"Gardener, birdwatcher, soup enthusiast. Out past the ring road.",
          "distance_km":62,"liked_you":true,
          "interests":["gardening","birdwatching","soup season","seed packets"],
          "prompt_q":"What is growing right now?",
          "prompt_a":"Too many tomatoes and one very smug courgette.",
          "photos":["7","1"],"languages":["English"],
          "city":"Lakeside"}]"""

    private const val MATCHES_JSON = """
        [{"conversation_id":9101,"can_message":true,"expired":false,"hours_left":null,
          "user":{"id":9001,"username":"nora_guest","display_name":"Nora","age":27,
                  "gender":"woman","bio":"Bookshops, long walks, terrible puns.",
                  "distance_km":3,"photos":["2","5","9","1"],
                  "languages":["English","French"],"city":"Mill District"},
          "last_message":{"id":1,"body":"Okay the pun thing is a challenge. Bring your worst.","mine":false,"created_at":0}},
         {"conversation_id":9102,"can_message":false,"expired":false,"hours_left":19,
          "user":{"id":9003,"username":"wren_guest","display_name":"Wren","age":26,
                  "gender":"nonbinary","bio":"Vinyl digging and thrift flips.",
                  "distance_km":12,"photos":["5","8","10"],
                  "languages":["English","ASL"],"city":"Old Market"},
          "last_message":null}]"""

    fun cards(): List<Card> {
        val arr = JSONArray(CARDS_JSON)
        return (0 until arr.length()).map { Card.from(arr.getJSONObject(it)) }
    }

    fun matches(): List<MatchItem> {
        val arr = JSONArray(MATCHES_JSON)
        return (0 until arr.length()).map { MatchItem.from(arr.getJSONObject(it)) }
    }

    /** A tiny sample thread so chat is alive in the offline build. */
    fun messages(convId: Int): List<Msg> {
        val now = System.currentTimeMillis() / 1000
        return when (convId) {
            9101 -> listOf(
                Msg(1, false, "Okay the pun thing is a challenge. Bring your worst.", now - 18_000),
                Msg(2, true, "I once lost a date to a bad coffee joke. She left with the espresso machine.", now - 14_400),
                Msg(3, false, "The machine always had better odds. Tea this weekend?", now - 7_200),
            )
            else -> emptyList()
        }
    }
}

/**
 * Things the offline sandbox creates as you use it: matches you sparked,
 * messages you sent, her replies. Lives for the process, never the network.
 */
object DemoState {
    private val extra = mutableListOf<MatchItem>()
    private val threads = mutableMapOf<Int, MutableList<Msg>>()

    /** A demo conversation id for a card: deterministic and clear of the seeds. */
    fun convFor(cardId: Int) = cardId + 102

    fun cardFor(convId: Int): Card? = extra.firstOrNull { it.convId == convId }?.card

    /** A fresh match sparks when you like someone who already liked you. */
    fun spark(card: Card): Int {
        val conv = convFor(card.id)
        if (extra.none { it.convId == conv }) {
            extra.add(MatchItem(conv, card, canMessage = true, expired = false,
                                hoursLeft = null, lastBody = null, lastMine = false))
            newMatches++
        }
        return conv
    }

    /** New matches the user hasn't opened yet — drives the nav badge. */
    var newMatches = 0

    /** The offline deck survives tab switches: you don't re-swipe the world. */
    var deck: MutableList<Card>? = null

    fun matchItems(): List<MatchItem> = extra

    // --- safety spool (spec 5.6, offline build) ----------------------------
    private val blockedIds = mutableSetOf<Int>()
    private val unmatchedConvs = mutableSetOf<Int>()
    private val clearedConvs = mutableSetOf<Int>()
    val reports = mutableListOf<String>()

    fun isBlocked(userId: Int) = blockedIds.contains(userId)

    /** Block hides both ways: out of the deck, matches, and threads. */
    fun block(userId: Int) {
        blockedIds.add(userId)
        deck?.removeAll { it.id == userId }
        extra.removeAll { it.card.id == userId }
    }

    fun report(userId: Int, category: String) {
        reports.add("$category|$userId")
    }

    fun unmatch(convId: Int) {
        unmatchedConvs.add(convId)
        extra.removeAll { it.convId == convId }
        threads.remove(convId)
    }

    fun isUnmatched(convId: Int) = unmatchedConvs.contains(convId)

    fun clearThread(convId: Int) {
        threads.remove(convId)
        clearedConvs.add(convId)
    }

    fun isCleared(convId: Int) = clearedConvs.contains(convId)

    /** Matches the member should still see: not blocked, not unmatched. */
    fun visibleMatches(): List<MatchItem> =
        extra.filter { !blockedIds.contains(it.card.id) && !unmatchedConvs.contains(it.convId) }

    fun thread(convId: Int): MutableList<Msg> = threads.getOrPut(convId) { mutableListOf() }

    private val noraReplies = listOf(
        "Bold. Suspicious. I like it.",
        "That is objectively a great answer and also a great pun.",
        "Tea this weekend is still on, by the way. Non-negotiable.",
        "My cat just knocked something over in agreement.",
    )
    private val freshReplies = listOf(
        "Hi — you were right to like me first. What is your cosy ritual?",
        "Okay I have read this three times. Cute. Also: what are we drinking?",
        "You have good prompt energy. Tell me your Sunday plan.",
    )

    fun replyFor(convId: Int, index: Int): String {
        val pool = if (convId == 9101) noraReplies else freshReplies
        return pool[index % pool.size]
    }
}

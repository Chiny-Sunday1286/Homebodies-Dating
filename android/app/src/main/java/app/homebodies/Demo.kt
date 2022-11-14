package app.homebodies

import org.json.JSONArray
import org.json.JSONObject

/**
 * Bundled sample data: the entire GUI stays browsable with zero network,
 * which is also the contract test that no feature silently needs the web.
 */
object Demo {
    fun me() = JSONObject(
        """{"id":1,"username":"guest","display_name":"Rae","gender":"woman","age":28,
           "bio":"Kicking the tires offline — connect when you're back online.",
           "settings":{"intent":"relationship","show_gender":"women",
                       "age_min":25,"age_max":38,"radius_km":50}}"""
    )

    private const val CARDS_JSON = """
        [{"id":9001,"username":"nora_guest","display_name":"Nora","age":27,"gender":"woman",
          "bio":"Bookshops, long walks, terrible puns. Swipe right if you have a favourite tea.",
          "distance_km":3},
         {"id":9002,"username":"iris_guest","display_name":"Iris","age":31,"gender":"woman",
          "bio":"Ceramicist. Two cats who run the house. Tea over coffee, always.",
          "distance_km":7},
         {"id":9003,"username":"wren_guest","display_name":"Wren","age":26,"gender":"nonbinary",
          "bio":"Vinyl digging, thrift flips, and a strong opinion about cereal.",
          "distance_km":12},
         {"id":9004,"username":"maya_guest","display_name":"Maya","age":29,"gender":"woman",
          "bio":"Weekend hikes, weekday novels. Looking for someone to ruin playlists with.",
          "distance_km":21}]"""

    private const val MATCHES_JSON = """
        [{"conversation_id":9101,"can_message":true,"expired":false,"hours_left":null,
          "user":{"id":9001,"username":"nora_guest","display_name":"Nora","age":27,
                  "gender":"woman","bio":"Bookshops, long walks, terrible puns.",
                  "distance_km":3},
          "last_message":{"id":1,"body":"Okay the pun thing is a challenge. Bring your worst.","mine":false,"created_at":0}},
         {"conversation_id":9102,"can_message":false,"expired":false,"hours_left":19,
          "user":{"id":9003,"username":"wren_guest","display_name":"Wren","age":26,
                  "gender":"nonbinary","bio":"Vinyl digging and thrift flips.",
                  "distance_km":12},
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

package dev.mahit.tv;

import org.json.JSONArray;
import org.json.JSONObject;

/** InSight (WellyTools.insight): the music credits; Catch Me Up (catch_up): what to recap, never what's next. */
public class InsightTest {
    private static void ok(boolean v, String m) { if (!v) throw new AssertionError(m); }

    private static JSONArray crew(String list) throws Exception {
        return new JSONObject("{\"crew\":" + list + "}").getJSONArray("crew");
    }

    public static void main(String[] args) throws Exception {
        // A film's credits: one job each, the director left out, the composer named once.
        JSONArray film = crew("[{\"name\":\"A Director\",\"job\":\"Director\"},"
                + "{\"name\":\"Hans Zimmer\",\"job\":\"Original Music Composer\"},"
                + "{\"name\":\"Hans Zimmer\",\"job\":\"Original Music Composer\"},"
                + "{\"name\":\"Sue Super\",\"job\":\"Music Supervisor\"}]");
        JSONArray m = WellyTools.musicCredits(film);
        ok(m.length() == 2, "film: composer and supervisor, once each: " + m);
        ok(m.getJSONObject(0).getString("name").equals("Hans Zimmer") && m.getJSONObject(1).getString("job").equals("Music Supervisor"), "film order");
        // A show's aggregate credits: a person's jobs in a list.
        JSONArray show = crew("[{\"name\":\"Ramin\",\"jobs\":[{\"job\":\"Original Music Composer\"},{\"job\":\"Producer\"}]},"
                + "{\"name\":\"Writer\",\"jobs\":[{\"job\":\"Writer\"}]}]");
        m = WellyTools.musicCredits(show);
        ok(m.length() == 1 && m.getJSONObject(0).getString("name").equals("Ramin"), "show: the composer only: " + m);
        ok(WellyTools.musicCredits(null).length() == 0, "no crew");
        // "I've seen Dune": the whole title, or all of it before its colon; "Harry Potter" is eight films.
        ok(WellyTools.named("Dune", "dune") && WellyTools.named("The Office", "the office") && WellyTools.named("Office", "The Office")
                && WellyTools.named("Avatar: The Last Airbender", "avatar") && !WellyTools.named("Harry Potter and the Goblet of Fire", "harry potter")
                && !WellyTools.named("A Ghost Story", "a ghost") && !WellyTools.named("Dune", "?"), "the title they named");
        // "Heat" is the film, though TMDB lists WWE Heat first; people never count; nothing named so: the first.
        JSONArray heat = new JSONArray("[{\"media_type\":\"person\",\"id\":1,\"name\":\"Heat\"},{\"media_type\":\"tv\",\"id\":2,\"name\":\"WWE Heat\"},{\"media_type\":\"movie\",\"id\":949,\"title\":\"Heat\"}]");
        ok(WellyTools.best(heat, "multi", "heat").getInt("id") == 949 && WellyTools.best(heat, "multi", "wwe").getInt("id") == 2 && WellyTools.best(new JSONArray(), "multi", "x") == null
                && WellyTools.best(null, "tv", "x") == null, "an exact title wins");
        // Catch Me Up: before S2 E5 → S2 up to E4; before S3 E1 → all of S2; S1 E1 or no season → nothing.
        ok(java.util.Arrays.equals(WellyTools.catchUpRange(2, 5), new int[] {2, 4}), "mid-season");
        ok(java.util.Arrays.equals(WellyTools.catchUpRange(3, 1), new int[] {2, Integer.MAX_VALUE}), "a new season: the last one whole");
        ok(java.util.Arrays.equals(WellyTools.catchUpRange(3, 0), new int[] {2, Integer.MAX_VALUE}), "episode unknown: the season before");
        ok(WellyTools.catchUpRange(1, 1)[0] == 0 && WellyTools.catchUpRange(0, 4)[0] == 0, "nothing before, or no season");
        ok(WatchNext.leading("2") == 2 && WatchNext.leading("12A") == 12 && WatchNext.leading("") == 0 && WatchNext.leading(null) == 0
                && WatchNext.leading("Special") == 0, "display numbers");
        // Family Pick: genres two or more share come first; a show's genre turned into a film's.
        java.util.Map<Integer, Integer> a = new java.util.HashMap<>(), b = new java.util.HashMap<>(), c = new java.util.HashMap<>();
        a.put(28, 3); a.put(35, 1); a.put(27, 5);   // action, comedy, horror (only a likes horror)
        b.put(35, 2); b.put(28, 1);
        c.put(35, 1); c.put(878, 4);
        java.util.List<Integer> g = WellyTools.sharedGenres(java.util.Arrays.asList(a, b, c));
        ok(g.equals(java.util.Arrays.asList(35, 28)), "shared: comedy (3 people), action (2), not horror or sci-fi: " + g);
        g = WellyTools.sharedGenres(java.util.Arrays.asList(a, new java.util.HashMap<Integer, Integer>()));
        ok(g.get(0) == 27 && g.size() == 3, "nothing shared: one profile's taste, most watched first: " + g);
        ok(WellyTools.sharedGenres(new java.util.ArrayList<java.util.Map<Integer, Integer>>()).isEmpty(), "no tastes");
        ok(WellyTools.movieGenre(10759, true) == 28 && WellyTools.movieGenre(9648, true) == 9648 && WellyTools.movieGenre(10765, true) == 14
                && WellyTools.movieGenre(10762, true) == 0 && WellyTools.movieGenre(27, false) == 27, "show genres as film genres");
        // The Top Shelf's trailer: a YouTube Trailer, official first, then a Teaser; never a Featurette or another site.
        JSONArray videos = new JSONObject("{\"v\":[{\"site\":\"YouTube\",\"type\":\"Featurette\",\"key\":\"feat123\",\"official\":true},"
                + "{\"site\":\"Vimeo\",\"type\":\"Trailer\",\"key\":\"vimeo12\",\"official\":true},"
                + "{\"site\":\"YouTube\",\"type\":\"Teaser\",\"key\":\"teaser1\",\"official\":true},"
                + "{\"site\":\"YouTube\",\"type\":\"Trailer\",\"key\":\"fanmade\",\"official\":false},"
                + "{\"site\":\"YouTube\",\"type\":\"Trailer\",\"key\":\"real_Tr-1\",\"official\":true}]}").getJSONArray("v");
        ok("real_Tr-1".equals(TrailerView.pickTrailer(videos)), "trailer: the official one");
        ok("".equals(TrailerView.pickTrailer(new JSONObject("{\"v\":[{\"site\":\"YouTube\",\"type\":\"Clip\",\"key\":\"clip123\"}]}").getJSONArray("v"))), "trailer: none");
        ok("".equals(TrailerView.pickTrailer(new JSONObject("{\"v\":[{\"site\":\"YouTube\",\"type\":\"Trailer\",\"key\":\"x');alert(1)//\"}]}").getJSONArray("v"))), "trailer: an odd id");
        ok(TrailerView.page("real_Tr-1").contains("videoId:'real_Tr-1'"), "trailer page");
        boolean refused = false;
        try { TrailerView.page("a'b"); } catch (IllegalArgumentException e) { refused = true; }
        ok(refused, "trailer page: only a plain id");
        // SmartTube takes YouTube's video links only, not the app's home or other sites.
        ok(TrailerView.youTubeVideo("https://www.youtube.com/watch?v=LY19rHKAaAg") && TrailerView.youTubeVideo("https://youtu.be/LY19rHKAaAg")
                && TrailerView.youTubeVideo("https://m.youtube.com/shorts/abc123"), "youtube video links");
        ok(!TrailerView.youTubeVideo("https://www.youtube.com/") && !TrailerView.youTubeVideo("https://www.youtube.com.evil.com/watch?v=x")
                && !TrailerView.youTubeVideo("https://www.netflix.com/title/1") && !TrailerView.youTubeVideo(null), "not youtube videos");
        // The US rating a Kids profile goes by: a film's first certification that isn't empty, a show's rating; else none.
        ok("PG".equals(WellyTools.usRating(new JSONObject("{\"results\":[{\"iso_3166_1\":\"DE\",\"release_dates\":[{\"certification\":\"16\"}]},"
                + "{\"iso_3166_1\":\"US\",\"release_dates\":[{\"certification\":\"\"},{\"certification\":\"PG\"}]}]}"))), "film rating");
        ok("TV-MA".equals(WellyTools.usRating(new JSONObject("{\"results\":[{\"iso_3166_1\":\"US\",\"rating\":\"TV-MA\"}]}"))), "show rating");
        ok("".equals(WellyTools.usRating(new JSONObject("{\"results\":[{\"iso_3166_1\":\"DE\",\"rating\":\"6\"}]}")))
                && "".equals(WellyTools.usRating(new JSONObject("{}"))), "no US rating");
        // A team named by its city, its short name or a word of its whole name; the game from that team's side.
        JSONArray teams = new JSONArray("[{\"team\":{\"id\":\"13\",\"displayName\":\"Los Angeles Lakers\",\"shortDisplayName\":\"Lakers\",\"abbreviation\":\"LAL\",\"location\":\"Los Angeles\"}},"
                + "{\"team\":{\"id\":\"12\",\"displayName\":\"LA Clippers\",\"shortDisplayName\":\"Clippers\",\"abbreviation\":\"LAC\",\"location\":\"LA\"}}]");
        ok(WellyTools.matchTeam(teams, "the Lakers").optString("id").equals("13") && WellyTools.matchTeam(teams, "lac").optString("id").equals("12"), "team by name");
        ok(WellyTools.matchTeam(teams, "Angeles").optString("id").equals("13") && WellyTools.matchTeam(teams, "Celtics") == null, "team by a word, or none");
        JSONObject event = new JSONObject("{\"date\":\"2026-12-15T03:00Z\",\"name\":\"New Orleans at Los Angeles\",\"competitions\":[{\"competitors\":["
                + "{\"id\":\"13\",\"homeAway\":\"home\",\"winner\":true,\"score\":{\"displayValue\":\"111\"},\"team\":{\"displayName\":\"Los Angeles Lakers\"}},"
                + "{\"id\":\"3\",\"homeAway\":\"away\",\"winner\":false,\"score\":{\"displayValue\":\"103\"},\"team\":{\"displayName\":\"New Orleans Pelicans\"}}]}]}");
        JSONObject game = (JSONObject) WellyTools.game(event, "13");
        ok(game.optBoolean("won") && game.optBoolean("home") && game.optString("their_score").equals("111") && game.optString("other_score").equals("103")
                && game.optString("against").equals("New Orleans Pelicans"), "the game, from their side: " + game);
        java.util.TimeZone was = java.util.TimeZone.getDefault();
        java.util.TimeZone.setDefault(java.util.TimeZone.getTimeZone("America/New_York"));
        String local = ((JSONObject) WellyTools.game(event, "13")).optString("when");
        java.util.TimeZone.setDefault(was);
        ok(local.equals("Monday, December 14, 10:00 PM"), "in the TV's own time, not ESPN's: " + local);
        ok(WellyTools.game(null, "13") == JSONObject.NULL, "no game");
        // Where it's on: for the model, and at the end of what Welly says without one.
        JSONObject cbs = new JSONObject("{\"geoBroadcasts\":[{\"media\":{\"shortName\":\"CBS\"}}]}"), cw = new JSONObject("{\"geoBroadcasts\":[{\"media\":{\"shortName\":\"CW\"}}]}");
        JSONObject next = WellyTools.whereOn(new JSONObject("{\"against\":\"Bills\",\"date\":\"2026-12-27T19:00Z\"}"), GameOn.of(cbs, p -> false));
        ok(next.optString("channel").equals("CBS") && next.optString("app").equals("Paramount+") && !next.optBoolean("app_on_this_tv", true), "channel and app: " + next);
        JSONObject bare = WellyTools.whereOn(new JSONObject(), GameOn.of(cw, p -> true));
        ok(bare.optString("channel").equals("CW") && !bare.has("app") && !bare.has("app_on_this_tv"), "a channel without an app");
        ok(!WellyTools.whereOn(new JSONObject(), null).has("channel"), "no channel announced");
        // The last game and the next one, whichever way ESPN lists them (soccer: newest first).
        String post = "\",\"status\":{\"type\":{\"state\":\"post\"}}}", pre = "\",\"status\":{\"type\":{\"state\":\"pre\"}}}";
        JSONArray season = new JSONArray("[{\"date\":\"2026-12-13T14:00Z" + post + ",{\"date\":\"2026-12-06T16:30Z" + post
                + ",{\"date\":\"2026-12-27T19:00Z" + pre + ",{\"date\":\"2026-12-20T16:30Z" + pre + "]");
        ok(WellyTools.nearest(season, true).optString("date").startsWith("2026-12-13") && WellyTools.nearest(season, false).optString("date").startsWith("2026-12-20")
                && WellyTools.nearest(new JSONArray(), true) == null, "the last game and the next");
        // A league's games: playing first, then the nearest to now, before or after it, so old results can't push out tonight's.
        String live = "\",\"status\":{\"type\":{\"state\":\"in\"}}}";
        JSONArray board = new JSONArray("[{\"date\":\"2026-12-24T18:00Z" + post + ",{\"date\":\"2026-12-27T14:00Z" + post + ",{\"date\":\"2026-12-27T18:00Z" + live
                + ",{\"date\":\"2026-12-27T21:00Z" + pre + ",{\"date\":\"2026-12-29T01:15Z" + pre + ",7]");
        StringBuilder order = new StringBuilder();
        for (JSONObject ev : WellyTools.nearestFirst(board, WellyLine.time("2026-12-27T19:00Z"))) order.append(ev.optString("date").substring(8, 13)).append(' ');
        ok(order.toString().equals("27T18 27T21 27T14 29T01 24T18 "), "the order: " + order);
        ok(WellyTools.nearestFirst(null, 0).isEmpty(), "no games");
        // When a game starts, in the TV's own time: only when ESPN knows it.
        String when = "{\"date\":\"2026-12-26T01:15Z\",\"status\":{\"type\":{\"name\":\"STATUS_SCHEDULED\",\"state\":\"pre\"}},\"competitions\":[{\"timeValid\":true}]}";
        long kick = WellyLine.time("2026-12-26T01:15Z");
        ok(WellyLine.kickoff(new JSONObject(when)) == kick, "a game to come");
        ok(WellyLine.kickoff(new JSONObject(when.replace("true", "false"))) == 0, "the time isn't set yet");
        ok(WellyLine.kickoff(new JSONObject(when.replace("SCHEDULED", "DELAYED"))) == 0, "delayed: ESPN's words");
        ok(WellyLine.kickoff(new JSONObject("{}")) == 0, "nothing known");
        ok(WellyLine.kickoff(new JSONObject("{\"date\":\"2026-12-26T01:15Z\",\"competitions\":[{\"status\":{\"type\":{\"name\":\"STATUS_SCHEDULED\"}}}]}")) == kick, "a team's schedule");
        java.util.TimeZone east = java.util.TimeZone.getTimeZone("America/New_York"), paris = java.util.TimeZone.getTimeZone("Europe/Paris");
        ok(WellyLine.daysAhead(kick, WellyLine.time("2026-12-25T06:00Z"), east) == 0 && WellyLine.daysAhead(kick, WellyLine.time("2026-12-25T06:00Z"), paris) == 1, "tonight there, tomorrow here");
        ok(WellyLine.daysAhead(kick, WellyLine.time("2026-12-25T04:59Z"), east) == 1, "a minute before midnight");
        ok(WellyLine.daysAhead(WellyLine.time("2027-01-02T01:00Z"), kick, east) == 7, "over New Year");
        ok(WellyLine.daysAhead(WellyLine.time("2027-03-14T23:00Z"), WellyLine.time("2027-03-14T05:30Z"), east) == 0
                && WellyLine.daysAhead(WellyLine.time("2027-03-15T04:30Z"), WellyLine.time("2027-03-14T05:30Z"), east) == 1, "the day the clocks change");
        // Wikipedia: the edition for the TV's language, and what Welly says without an AI.
        ok(WellyTools.wikiLanguage("zh-TW").equals("zh") && WellyTools.wikiLanguage("pt").equals("pt") && WellyTools.wikiLanguage("").equals("en"), "wiki editions");
        ok(WellyTools.firstSentences("Tom Hanks is an actor. He was born in 1956. He won two Oscars.", 2).equals("Tom Hanks is an actor. He was born in 1956."), "two sentences");
        ok(WellyTools.firstSentences("No full stop here", 2).equals("No full stop here"), "no sentence end");
        // A search that failed because of the internet says so; anything else just didn't work.
        ok(WellyTools.unreachable("Unable to resolve host \"api.tmdb.org\": No address associated with hostname") && WellyTools.unreachable("timeout")
                && WellyTools.unreachable("failed to connect to api.tmdb.org/1.2.3.4 (port 443) after 6000ms") && WellyTools.unreachable("api.tmdb.org answered HTTP 503"), "no internet");
        ok(!WellyTools.unreachable("no TMDB key on this TV, so no title search") && !WellyTools.unreachable("api.tmdb.org answered HTTP 401") && !WellyTools.unreachable(""), "not the internet");
        System.out.println("InsightTest: passed");
    }
}

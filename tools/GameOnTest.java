package dev.mahit.tv;

import org.json.JSONObject;

import java.util.Arrays;
import java.util.HashSet;
import java.util.Set;

/** Where a game is on: which of ESPN's channels is named, and which app opens it. */
public final class GameOnTest {
    private static int checks;
    private static final String[] TV = {"com.cbs.ott", "com.peacocktv.peacockandroid", "com.disney.disneyplus", "com.wbd.stream",
        "com.amazon.amazonvideo.livingroom"};

    private static void ok(boolean value, String message) {
        checks++;
        if (!value) throw new AssertionError(message);
    }

    private static String c(String type, String market, String name) {
        return "{\"type\":{\"shortName\":\"" + type + "\"}," + (market == null ? "" : "\"market\":{\"type\":\"" + market + "\"},")
                + "\"media\":{\"shortName\":\"" + name + "\"}}";
    }

    private static String tv(String name) {
        return c("TV", "National", name);
    }

    private static GameOn on(String key, String[] apps, String... entries) throws Exception {
        Set<String> has = new HashSet<>(Arrays.asList(apps));
        return GameOn.of(new JSONObject("{\"" + key + "\":[" + String.join(",", entries) + "]}"), has::contains);
    }

    private static void is(GameOn g, String channel, String app, String pkg) {
        String got = g == null ? "nothing" : g.channel + ", " + g.app + ", " + g.pkg;
        ok(got.equals(channel + ", " + app + ", " + pkg), "wanted " + channel + ", " + app + ", " + pkg + "; got " + got);
    }

    public static void main(String[] args) throws Exception {
        String geo = "geoBroadcasts";
        is(on(geo, TV, tv("CBS")), "CBS", "Paramount+", "com.cbs.ott");
        is(on(geo, TV, tv("ABC")), "ABC", "Disney+", "com.disney.disneyplus");
        is(on(geo, new String[] {"com.disney.disneyplus", "com.espn.gtv"}, tv("ABC")), "ABC", "ESPN", "com.espn.gtv");
        is(on(geo, TV, tv("Fox")), "Fox", "Fox One", null);
        is(on(geo, TV, c("Streaming", "National", "Prime Video")), "Prime Video", "Prime Video", "com.amazon.amazonvideo.livingroom");
        is(on(geo, TV, tv("TNT"), tv("truTV")), "TNT", "HBO Max", "com.wbd.stream");
        is(on(geo, TV, tv("Fox"), c("STREAMING", "National", "Peacock")), "Peacock", "Peacock", "com.peacocktv.peacockandroid");   // the first that opens

        // A Spanish channel only when it's the only one.
        is(on(geo, TV, tv("USA Net"), c("STREAMING", "National", "Universo")), "USA Network", null, null);
        is(on(geo, TV, tv("Universo")), "Universo", "Peacock", "com.peacocktv.peacockandroid");

        // Radio and the teams' own channels say nothing about where to watch.
        ok(on(geo, TV, c("Radio", "National", "ERADM"), c("TV", "Home", "MNMT"), c("TV", "Away", "NESN")) == null, "radio and local channels");
        is(on(geo, TV, c("Radio", "National", "ERADM"), tv("ESPN")), "ESPN", "Disney+", "com.disney.disneyplus");

        // A team's schedule: the same entries under "broadcasts", and soccer's have no market.
        is(on("broadcasts", TV, tv("CBS")), "CBS", "Paramount+", "com.cbs.ott");
        is(on("broadcasts", TV, c("TV", null, "NBC"), c("TV", null, "Tele")), "NBC", "Peacock", "com.peacocktv.peacockandroid");
        // The scoreboard's own "broadcasts" has another shape: never a channel, never a crash.
        ok(on("broadcasts", TV, "{\"market\":\"national\",\"names\":[\"NBC\"]}") == null, "the scoreboard's short list");

        // ESPN's short names, as they're said.
        is(on(geo, TV, tv("NFL Net")), "NFL Network", null, null);
        is(on(geo, TV, tv("NHL Net")), "NHL Network", null, null);
        is(on(geo, TV, tv("MLB Net")), "MLB Network", null, null);
        is(on(geo, TV, c("Streaming", "National", "ESPN Unlmtd")), "ESPN Unlimited", "Disney+", "com.disney.disneyplus");

        is(on(geo, TV, tv("Victory+")), "Victory+", null, null);   // a channel nobody told us about
        ok(on(geo, TV) == null && GameOn.of(new JSONObject("{}"), p -> true) == null && GameOn.of(null, p -> true) == null, "no channel announced");
        ok(on(geo, TV, "{}", "null", "7", "{\"media\":{}}", "{\"type\":3,\"media\":{\"shortName\":\"\"}}") == null, "broken entries");
        is(on(geo, TV, "{}", tv("CBS")), "CBS", "Paramount+", "com.cbs.ott");
        ok(GameOn.of(new JSONObject("{\"geoBroadcasts\":[" + tv("CBS") + "]}"), null) == null, "outside the US");
        System.out.println("GameOnTest: " + checks + " checks passed");
    }
}

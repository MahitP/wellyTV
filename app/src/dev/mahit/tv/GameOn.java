package dev.mahit.tv;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Predicate;

/**
 * Where a game is on (docs/superpowers/specs/2026-12-22-wheres-the-game-design.md): ESPN's channels → the one to name and
 * the app that shows it. US rights, checked 2026-12-22 for the 2026-27 season: they change every summer. No Android in
 * here, for tools/GameOnTest; web/data.js's gameChannel follows the same rules for the name.
 */
final class GameOn {
    /** App, the channels it shows, its packages. A channel on two rows: the first app that's on this TV. */
    private static final String[][] APPS = {
        {"Paramount+", "CBS|Paramount+", "com.cbs.ott", "com.cbs.ca"},
        {"Peacock", "NBC|NBCSN|Peacock|Telemundo|Tele|Universo", "com.peacocktv.peacockandroid", "com.peacock.peacockfiretv"},
        {"ESPN", "ESPN|ABC|ESPN2|ESPNU|ESPNEWS|ESPN+|ESPN Unlmtd|ESPN Deportes|SEC Network|SECN|SECN+|ACC Network|ACCN|ACCNX", "com.espn.gtv", "com.espn.score_center"},
        {"Disney+", "ESPN|ABC|ESPN2|ESPNU|ESPNEWS|ESPN+|ESPN Unlmtd|ESPN Deportes|SEC Network|SECN|SECN+|ACC Network|ACCN|ACCNX|Disney+", "com.disney.disneyplus"},
        {"HBO Max", "TNT|truTV|TBS|HBO Max|Max", "com.wbd.stream", "com.hbo.hbonow"},
        {"Fox One", "Fox|FOX|FS1|FS2|BTN|Big Ten Network|Fox Deportes|Fox One", "com.fox.foxone"},
        {"Prime Video", "Prime Video", "com.amazon.amazonvideo.livingroom", "com.amazon.firebat", "com.amazon.avod"},
        {"Apple TV", "Apple TV|Apple TV+", "com.apple.atve.androidtv.appletv", "com.apple.atve.sony.appletv", "com.apple.atve.amazon.appletv"},
        {"Netflix", "Netflix", "com.netflix.ninja"},
        {"Hulu", "Hulu", "com.hulu.livingroomplus", "com.hulu.plus"},
    };
    private static final String SPANISH = "|Telemundo|Tele|Universo|ESPN Deportes|Fox Deportes|";
    /** ESPN's short names nobody says. */
    private static final String[][] NAMES = {{"USA Net", "USA Network"}, {"Tele", "Telemundo"}, {"BTN", "Big Ten Network"},
        {"CBSSN", "CBS Sports Network"}, {"SECN", "SEC Network"}, {"ACCN", "ACC Network"},
        {"NFL Net", "NFL Network"}, {"NHL Net", "NHL Network"}, {"MLB Net", "MLB Network"}, {"ESPN Unlmtd", "ESPN Unlimited"}};

    final String channel;
    /** The app that shows it; null: none we know of. */
    final String app;
    /** Its package on this TV; null: it isn't here. */
    final String pkg;

    private GameOn(String channel, String app, String pkg) {
        this.channel = channel;
        this.app = app;
        this.pkg = pkg;
    }

    /** `has`: is this package on the TV; null outside the US, where none of this is true. Null: nothing to say. */
    static GameOn of(JSONObject competition, Predicate<String> has) {
        if (competition == null || has == null) return null;
        JSONArray all = competition.optJSONArray("geoBroadcasts");   // the scoreboard; a team's schedule keeps them in broadcasts
        if (all == null) all = competition.optJSONArray("broadcasts");
        List<String> english = new ArrayList<>(), spanish = new ArrayList<>();
        for (int i = 0; all != null && i < all.length(); i++) {
            JSONObject b = all.optJSONObject(i);
            JSONObject media = b == null ? null : b.optJSONObject("media");
            String name = media == null ? "" : media.optString("shortName").trim();
            if (name.isEmpty()) continue;
            JSONObject type = b.optJSONObject("type"), market = b.optJSONObject("market");
            if (type != null && "radio".equalsIgnoreCase(type.optString("shortName"))) continue;
            if (market != null && !"National".equalsIgnoreCase(market.optString("type"))) continue;   // soccer's schedule has no market
            (SPANISH.contains("|" + name + "|") ? spanish : english).add(name);
        }
        List<String> names = english.isEmpty() ? spanish : english;
        for (String name : names) {
            for (String[] a : APPS) {
                if (!shows(a, name)) continue;
                for (int p = 2; p < a.length; p++) if (has.test(a[p])) return new GameOn(said(name), a[0], a[p]);
            }
        }
        if (names.isEmpty()) return null;
        for (String[] a : APPS) if (shows(a, names.get(0))) return new GameOn(said(names.get(0)), a[0], null);
        return new GameOn(said(names.get(0)), null, null);
    }

    private static boolean shows(String[] app, String channel) {
        return ("|" + app[1] + "|").contains("|" + channel + "|");
    }

    private static String said(String name) {
        for (String[] n : NAMES) if (n[0].equals(name)) return n[1];
        return name;
    }
}

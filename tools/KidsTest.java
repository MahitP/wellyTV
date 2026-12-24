package dev.mahit.tv;

import java.util.Arrays;
import java.util.HashSet;
import java.util.Set;

/** Kids mode: the remote's lock file (allowed apps after "!kids") and which watched titles become posters. */
public final class KidsTest {
    private static int checks;

    private static void check(boolean value, String message) {
        checks++;
        if (!value) throw new AssertionError(message);
    }

    private static void ageLimit() {
        // The Top Shelf and the screensaver keep to a child's age limit.
        Recs.Pick r = new Recs.Pick(), pg = new Recs.Pick(), none = new Recs.Pick(), tube = new Recs.Pick();
        r.kind = pg.kind = none.kind = "movie";
        tube.kind = "youtube";
        r.cert = "R";
        pg.cert = "PG";
        none.cert = null;
        tube.cert = null;
        check(Kids.sees(r, false, false) && Kids.sees(none, false, false), "everyone else sees all");
        check(!Kids.sees(r, true, false) && Kids.sees(pg, true, false), "a child: PG, not R");
        check(!Kids.sees(pg, true, true), "Youngest Kids: not PG");
        check(!Kids.sees(none, true, false) && !Kids.sees(tube, true, false), "no rating stays out");
    }

    public static void main(String[] args) {
        ageLimit();
        String[] plain = {"com.netflix.ninja"}, kids = {"!kids", "com.google.android.youtube.tvkids"};
        check(AppLock.lockedIn(plain, "com.netflix.ninja", "dev.mahit.tv"), "App Lock: a listed app is locked");
        check(!AppLock.lockedIn(plain, "com.disney", "dev.mahit.tv"), "App Lock: others open");
        check(!AppLock.lockedIn(kids, "com.google.android.youtube.tvkids", "dev.mahit.tv"), "Kids: an allowed app opens");
        check(AppLock.lockedIn(kids, "com.netflix.ninja", "dev.mahit.tv"), "Kids: any other app is locked");
        check(!AppLock.lockedIn(kids, "dev.mahit.tv", "dev.mahit.tv"), "Kids: Welly itself never is");
        String[] limited = {"!kids 90", "com.google.android.youtube.tvkids"};
        check(AppLock.limitIn(limited) == 90, "Daily Limit: read from the first line");
        check(AppLock.limitIn(kids) == 0 && AppLock.limitIn(plain) == 0, "Daily Limit: none without a number");
        String[] theirs = {"!kids 90 mia", "com.google.android.youtube.tvkids"};
        check(AppLock.limitIn(theirs) == 90 && AppLock.limitOf(theirs).equals("mia") && AppLock.limitOf(limited).isEmpty(), "Daily Limit: whose it is");
        String used = AppLock.addUse("", "2026-12-23", "mia", 60_000);
        used = AppLock.addUse(used, "2026-12-23", "leo", 5_000);
        used = AppLock.addUse(used, "2026-12-23", "mia", 60_000);
        check(AppLock.usedIn(used, "2026-12-23", "mia") == 120_000 && AppLock.usedIn(used, "2026-12-23", "leo") == 5_000, "Daily Limit: each child's own time: " + used);
        check(AppLock.usedIn(used, "2026-12-24", "mia") == 0 && AppLock.usedIn(AppLock.addUse(used, "2026-12-24", "mia", 1), "2026-12-24", "mia") == 1, "a new day starts from nothing");
        check(AppLock.usedIn("rubbish\nmia x", "2026-12-23", "mia") == 0, "a broken file is no time");
        check(AppLock.asksFor("dev.mahit.tv#all") == null && AppLock.asksFor("dev.mahit.tv#panel").equals("com.android.tv.settings")
                && AppLock.asksFor("com.netflix.ninja").equals("com.netflix.ninja"), "the remote's buttons: All Apps is open, the Quick Panel is the TV's settings");
        check(AppLock.limitIn(new String[]{"!kids x"}) == 0, "Daily Limit: a bad number is none");
        check(!AppLock.lockedIn(limited, "com.google.android.youtube.tvkids", "dev.mahit.tv")
                && AppLock.lockedIn(limited, "com.netflix.ninja", "dev.mahit.tv"), "Daily Limit: still Kids mode");
        check(AppLock.lockedIn(new String[] {"!kids"}, "com.android.tv.settings", "dev.mahit.tv"), "Kids: nothing allowed, all locked");

        Set<String> allowed = new HashSet<>(Arrays.asList("com.disney.disneyplus"));
        WatchLog.Entry e = new WatchLog.Entry();
        e.title = "Bluey";
        e.pkg = "com.disney.disneyplus";
        check(Kids.poster(e, allowed), "a show in an allowed app is a poster");
        e.hidden = true;
        check(!Kids.poster(e, allowed), "a hidden one isn't");
        e.hidden = false;
        e.pkg = "com.netflix.ninja";
        check(!Kids.poster(e, allowed), "nor one from an app that isn't allowed");
        e.pkg = "com.disney.disneyplus";
        e.title = " ";
        check(!Kids.poster(e, allowed), "nor one without a name");
        for (String r : new String[] {"G", "PG", " pg "}) check(Kids.fits("movie", r, false), "a film rated " + r);
        for (String r : new String[] {"PG-13", "R", "NC-17", "NR", "", null, "TV-G"}) check(!Kids.fits("movie", r, false), "not a film rated " + r);
        for (String r : new String[] {"TV-Y", "TV-Y7", "TV-G", "TV-PG"}) check(Kids.fits("tv", r, false), "a show rated " + r);
        for (String r : new String[] {"TV-14", "TV-MA", "", null, "PG"}) check(!Kids.fits("tv", r, false), "not a show rated " + r);
        check(Kids.fits("movie", "G", true) && !Kids.fits("movie", "PG", true) && Kids.fits("tv", "TV-Y", true) && !Kids.fits("tv", "TV-PG", true), "little ones");
        // A child's search asks only for what they may open; without this, "something funny" was twenty films on other apps.
        String film = Kids.search("movie", false, "8|337", false), show = Kids.search("tv", false, "8", false);
        check(film.contains("with_watch_providers=8%7C337"), "only on their apps");
        check(film.contains("certification_country=US&certification.lte=PG") && Kids.search("movie", true, "8", false).contains("certification.lte=G"), "only their ratings");
        check(show.contains("with_genres=10762%7C10751") && !show.contains("certification"), "shows have no rating to ask for: kids' and family ones");
        check(!Kids.search("tv", false, "8", true).contains("with_genres"), "unless they asked for a kind");
        check(!Kids.search("movie", false, "", false).contains("providers"), "no service known: no service asked for");
        // The Dock's posters: what they opened stays unless its rating is known to be above their limit.
        check(!Kids.stays("movie", "PG-13", false) && !Kids.stays("tv", "TV-MA", false) && !Kids.stays("movie", "PG", true), "above their limit: not in the Dock");
        check(Kids.stays("movie", "PG", false) && Kids.stays("tv", "TV-Y", true) && Kids.stays("movie", "", true) && Kids.stays("tv", "NR", true) && Kids.stays("tv", null, false), "theirs, or not rated: it stays");
        // Daily Limit: once the time is up it closes what they watch, never Settings (a grown-up is giving more) or the screensaver.
        String us = "dev.mahit.tv", set = "dev.mahit.tv.SettingsActivity";
        check(AppLock.limitWaits(false, us, set) && AppLock.limitWaits(false, us, "dev.mahit.tv.Screensaver") && AppLock.limitWaits(false, us, "android.service.dreams.DreamActivity"), "Settings and the screensaver stay");
        check(AppLock.limitWaits(true, us, "android.app.AlertDialog"), "a pop-up in Settings is still Settings");
        check(!AppLock.limitWaits(false, us, "android.widget.FrameLayout"), "our volume bar over an app isn't Settings");
        check(!AppLock.limitWaits(true, "com.netflix.ninja", "com.netflix.ninja.MainActivity") && !AppLock.limitWaits(true, us, "dev.mahit.tv.QuickPanelActivity"), "an app ends it");
        check(!AppLock.limitWaits(true, "com.android.tv.settings", set) && !AppLock.limitWaits(true, null, null), "only ours");
        System.out.println("KidsTest: " + checks + " checks passed");
    }
}

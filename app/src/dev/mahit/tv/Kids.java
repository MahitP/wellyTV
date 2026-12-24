package dev.mahit.tv;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;

import java.io.File;
import java.io.FileOutputStream;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/**
 * Kids mode's Dock (a `kids` profile): the shows the child watches in the allowed apps come first, as big posters that
 * open straight into the title (the address the app gave), then the allowed apps. Holding OK on a poster hides it, as
 * Hide from Continue Watching does. The pictures are TMDB's backdrops, fetched once in the background and kept in
 * cache/kids; without a TMDB key a poster shows its app's card and the title under it.
 */
final class Kids {
    private Kids() {}

    static final int MAX_SHOWS = 6;
    /** The Dock's tiles in Kids mode: this much bigger, fewer at a time. */
    static final float DOCK_SCALE = 1.35f;
    static final int DOCK_SHOWN = 4;

    /**
     * A title a kids profile may see, by its US rating: films G and PG, shows TV-Y, TV-Y7, TV-G and TV-PG; with `little`,
     * only G, TV-Y and TV-G. One without a rating is left out. Pure, for the test.
     */
    static boolean fits(String kind, String rating, boolean little) {
        String r = rating == null ? "" : rating.trim().toUpperCase(Locale.ROOT);
        if ("movie".equals(kind)) return r.equals("G") || !little && r.equals("PG");
        return r.equals("TV-Y") || r.equals("TV-G") || !little && (r.equals("TV-Y7") || r.equals("TV-Y7-FV") || r.equals("TV-PG"));
    }

    /**
     * What a child's search adds to TMDB's discover: only their apps' services (joined by "|"), and their ratings; shows have
     * none to ask for, so kids' and family ones, unless they asked for a genre. Pure, for the test.
     */
    static String search(String kind, boolean little, String providers, boolean genre) {
        return (providers.isEmpty() ? "" : "&with_watch_providers=" + providers.replace("|", "%7C"))
                + ("movie".equals(kind) ? "&certification_country=US&certification.lte=" + (little ? "G" : "PG") : genre ? "" : "&with_genres=10762%7C10751");
    }

    /** Whether a profile (`kids`, `little`) sees this title on the home screen and the screensaver. Pure, for the test. */
    static boolean sees(Recs.Pick p, boolean kids, boolean little) {
        return !kids || fits(p.kind, p.cert, little);
    }

    /** "Youngest Kids" in Settings › Welly: only G, TV-Y and TV-G. */
    static boolean little(Context c) {
        return little(c, ProfileManager.current(c));
    }

    static boolean little(Context c, ProfileManager.Profile p) {
        return p.kids() && ProfileManager.prefs(c, p).getBoolean("kidsLittle", false);
    }

    static void setLittle(Context c, ProfileManager.Profile p, boolean on) {
        ProfileManager.prefs(c, p).edit().putBoolean("kidsLittle", on).apply();
    }

    /** The poster items for the current (kids) profile, newest first. `fetch`: may ask TMDB (off the UI thread only). */
    static List<HomeApps.Item> shows(Context c, boolean fetch) {
        List<HomeApps.Item> out = new ArrayList<>();
        Set<String> seen = new HashSet<>();
        for (WatchLog.Entry e : WatchLog.list(c)) {
            if (out.size() >= MAX_SHOWS) break;
            if (!poster(e, AppLock.allowedApps(c)) || !seen.add(e.title.toLowerCase(Locale.ROOT)) || !stays(c, e, fetch)) continue;
            HomeApps.Item it = HomeApps.app(e.pkg, e.title, e.uri == null || e.uri.isEmpty() ? null : e.uri);
            it.key = "kids:" + e.pkg + ":" + e.title;
            it.title = e.title;
            it.mediaKind = e.kind;
            it.tmdbId = e.tmdbId;
            Bitmap art = art(c, e.title, "tv".equals(e.kind), fetch);
            if (art != null) it.setTile(art);
            else HomeApps.compose(c, it, true);
            out.add(it);
        }
        return out;
    }

    /**
     * Another TV's offer as the first poster (Continue on any TV): `pkg` is an allowed app here, `title` what plays,
     * `label` the words on it. Off the main thread (the backdrop may be fetched).
     */
    static HomeApps.Item offer(Context c, String pkg, String app, String title, String label, String key) {
        HomeApps.Item it = HomeApps.app(pkg, app);
        it.key = "offer:" + key;
        it.title = label;
        Bitmap art = title.isEmpty() ? null : art(c, title, false, true);
        if (art != null) it.setTile(art);
        else HomeApps.compose(c, it, true);
        return it;
    }

    /** A log entry that makes a poster: a named title from an allowed app. Pure, for the test. */
    static boolean poster(WatchLog.Entry e, Set<String> allowed) {
        return e != null && !e.hidden && e.title != null && !e.title.trim().isEmpty() && e.pkg != null && allowed.contains(e.pkg);
    }

    /** Whether a watched title may stay in the Dock: not once its US rating is known to be above their limit; not rated stays. Pure, for the test. */
    static boolean stays(String kind, String rating, boolean little) {
        String r = rating == null ? "" : rating.trim();
        return r.isEmpty() || r.equals("NR") || fits(kind, r, little);
    }

    /** Its rating, from cache/kids or asked once (`fetch`; no answer or none on TMDB is asked again after an hour). */
    private static boolean stays(Context c, WatchLog.Entry e, boolean fetch) {
        File dir = new File(c.getCacheDir(), "kids"), f = new File(dir, Integer.toHexString((e.kind + e.title.toLowerCase(Locale.ROOT)).hashCode()) + ".rated");
        String was = "";
        try {
            if (f.isFile()) was = new String(java.nio.file.Files.readAllBytes(f.toPath()), java.nio.charset.StandardCharsets.UTF_8);
            if (fetch && was.trim().isEmpty() && System.currentTimeMillis() - f.lastModified() > 3600_000L) {
                String said = Recs.titleRating(e.title, e.kind, e.tmdbId);
                was = said == null ? "" : said;
                //noinspection ResultOfMethodCallIgnored
                dir.mkdirs();
                java.nio.file.Files.write(f.toPath(), was.getBytes(java.nio.charset.StandardCharsets.UTF_8));
            }
        } catch (java.io.IOException x) {
            AppLog.w("kids rating: " + x.getClass().getSimpleName());
        }
        int at = was.indexOf(' ');
        return at <= 0 || stays(was.substring(0, at), was.substring(at + 1), little(c));
    }

    /** The title's TMDB backdrop, from cache/kids or fetched once (`fetch`; a miss, often only a bad connection, is tried again after an hour). */
    private static Bitmap art(Context c, String title, boolean show, boolean fetch) {
        File dir = new File(c.getCacheDir(), "kids");
        String name = Integer.toHexString(title.toLowerCase(Locale.ROOT).hashCode());
        File f = new File(dir, name + ".jpg"), miss = new File(dir, name + ".none");
        if (f.isFile()) return BitmapFactory.decodeFile(f.getPath());
        if (!fetch || miss.isFile() && System.currentTimeMillis() - miss.lastModified() < 3600_000L) return null;
        //noinspection ResultOfMethodCallIgnored
        dir.mkdirs();
        Bitmap b = Recs.titleBackdrop(title, show, 520, 312);
        try (FileOutputStream out = new FileOutputStream(b != null ? f : miss)) {
            if (b != null) b.compress(Bitmap.CompressFormat.JPEG, 88, out);
        } catch (Exception e) {
            AppLog.w("kids poster: " + e.getClass().getSimpleName());
        }
        return b;
    }
}

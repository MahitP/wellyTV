package dev.mahit.tv;

import android.content.Context;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.List;

/**
 * Watch history brought in from Netflix or YouTube (couch-tv #16, `tools/import_history.py`): a summary per profile and
 * service in files/history/<profile>~<service>.json, through the photo inbox. The newest and most watched feed the taste
 * (`load`), every title goes into the profile's seen list (`all`, SeenList), and Welly's prompt gets the channels only.
 */
final class History {
    private History() {}

    static final String PREFIX = "history~";
    static final int MAX_BYTES = 2 * 1024 * 1024, KEEP = 60;
    private static final String[] SERVICES = {"netflix", "youtube"};

    /** One profile's summary: shows (by episodes watched), films (newest first), YouTube channels (by videos). */
    static final class Taste {
        final List<String> shows = new ArrayList<>(), movies = new ArrayList<>(), channels = new ArrayList<>();

        boolean isEmpty() {
            return shows.isEmpty() && movies.isEmpty() && channels.isEmpty();
        }
    }

    static File dir(Context c) {
        return new File(c.getFilesDir(), "history");
    }

    /** What the inbox does with `history~<profile>~<service>.json` or `history~<profile>~clear`; false: not valid. */
    static boolean accept(Context c, File sent, String name) throws IOException {
        String part = name.substring(PREFIX.length());
        File d = dir(c);
        if (part.matches("[A-Za-z0-9_-]{1,40}~clear")) {
            String profile = part.substring(0, part.length() - "~clear".length());
            clear(c, profile);
            return true;
        }
        if (!part.matches("[A-Za-z0-9_-]{1,40}~(netflix|youtube)\\.json") || sent.length() > MAX_BYTES) return false;
        if (!d.isDirectory() && !d.mkdirs()) return false;
        File tmp = new File(d, "." + part + "." + android.os.Process.myPid());
        Files.copy(sent.toPath(), tmp.toPath(), java.nio.file.StandardCopyOption.REPLACE_EXISTING);
        if (!tmp.renameTo(new File(d, part))) tmp.delete();
        return true;
    }

    static void clear(Context c, String profile) {
        File[] mine = dir(c).listFiles((x, n) -> n.startsWith(profile + "~"));
        if (mine != null) for (File f : mine) //noinspection ResultOfMethodCallIgnored
            f.delete();
    }

    /** Every film and show of the profile's imports, for its seen list. */
    static List<SeenList.Title> all(Context c, String profile) {
        List<SeenList.Title> out = new ArrayList<>();
        for (String service : SERVICES) {
            File f = new File(dir(c), profile + "~" + service + ".json");
            if (!f.isFile() || f.length() > MAX_BYTES) continue;
            try {
                out.addAll(all(new String(Files.readAllBytes(f.toPath()), StandardCharsets.UTF_8), f.lastModified()));
            } catch (IOException | JSONException | RuntimeException e) {
                AppLog.w("history: " + f.getName() + ": " + e.getMessage());
            }
        }
        return out;
    }

    /** `at`: when it came, for titles without their days (sent by an older import_history.py). Pure, for the test. */
    static List<SeenList.Title> all(String json, long at) throws JSONException {
        List<SeenList.Title> out = new ArrayList<>();
        JSONObject o = new JSONObject(json);
        for (String key : new String[] {"shows", "movies"}) {
            JSONArray a = o.optJSONArray(key);
            for (int i = 0; a != null && i < a.length(); i++) {
                JSONObject e = a.optJSONObject(i);
                SeenList.Title t = new SeenList.Title();
                t.title = e == null ? "" : Glance.plain(e.optString("title"), 80);
                if (t.title.isEmpty()) continue;
                t.kind = key.equals("shows") ? "tv" : "movie";
                t.tmdb = Math.max(0, e.optLong("id"));
                t.first = e.optLong("first") > 0 ? e.optLong("first") * 1000 : at;
                t.last = Math.max(t.first, e.optLong("last") * 1000);
                t.part = 1;
                t.imported = true;
                out.add(t);
            }
        }
        return out;
    }

    /** The profile's summary from the services named (all of them: SERVICES); empty when none was sent. */
    static Taste load(Context c, String profile, String... services) {
        Taste t = new Taste();
        for (String service : services.length == 0 ? SERVICES : services) {
            File f = new File(dir(c), profile + "~" + service + ".json");
            if (!f.isFile() || f.length() > MAX_BYTES) continue;
            try {
                parse(new String(Files.readAllBytes(f.toPath()), StandardCharsets.UTF_8), t);
            } catch (IOException | JSONException | RuntimeException e) {
                AppLog.w("history: " + f.getName() + ": " + e.getMessage());
            }
        }
        return t;
    }

    /** When the profile's newest import came; 0 without one. */
    static long when(Context c, String profile) {
        long at = 0;
        for (String service : SERVICES) at = Math.max(at, new File(dir(c), profile + "~" + service + ".json").lastModified());
        return at;
    }

    static void parse(String json, Taste into) throws JSONException {
        JSONObject o = new JSONObject(json);
        titles(o.optJSONArray("shows"), into.shows);
        titles(o.optJSONArray("movies"), into.movies);
        titles(o.optJSONArray("channels"), into.channels);
    }

    private static void titles(JSONArray a, List<String> into) {
        if (a == null) return;
        for (int i = 0; i < a.length() && into.size() < KEEP; i++) {
            JSONObject o = a.optJSONObject(i);
            String t = o == null ? "" : Glance.plain(o.optString("title"), 80);
            if (!t.isEmpty() && !into.contains(t)) into.add(t);
        }
    }

    /**
     * The line Welly's prompt gets: only the YouTube channels. The shows and films stay on the TV, in the diary that
     * Taste sums up (design §5: the full list of what they watched never goes out).
     */
    static String prompt(Taste t) {
        if (t.channels.isEmpty()) return "";
        StringBuilder s = new StringBuilder();
        list(s, "YouTube channels they watch most (imported): ", t.channels, 10);
        return s.toString();
    }

    private static void list(StringBuilder s, String head, List<String> l, int max) {
        if (l.isEmpty()) return;
        s.append(head);
        for (int i = 0; i < l.size() && i < max; i++) s.append(i == 0 ? "" : "; ").append(l.get(i));
        s.append('\n');
    }
}

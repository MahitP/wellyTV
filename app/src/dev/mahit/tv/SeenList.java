package dev.mahit.tv;

import java.io.BufferedReader;
import java.io.BufferedWriter;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.OutputStreamWriter;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/**
 * Everything one profile has ever watched (docs/superpowers/specs/2026-12-15-welly-brain-design.md §4), so nothing seen is
 * suggested as new: no limit, no expiry, one line a title in files/welly/<id>.seen. The one-year diary (WellyMemory) is
 * what taste is made of; this only answers "have they seen it?". It never leaves the TV. Not thread-safe: WellyMemory locks.
 */
final class SeenList {
    static final class Title {
        String kind = "", title = "";   // "movie", "tv", or "" when nobody said
        long tmdb, first, last;
        float part;
        /** Only from an imported history: goes when that is cleared. */
        boolean imported;
    }

    private final File file;   // null for Guest
    private final boolean fresh;
    private final Set<Title> all = new LinkedHashSet<>();
    private final Map<String, Title> byId = new HashMap<>();
    private final Map<String, List<Title>> byName = new HashMap<>();

    SeenList(File file) {
        this.file = file;
        fresh = file != null && !file.exists();
        if (file != null && !fresh) load();
    }

    /** A backup's list instead of this one; false, with nothing changed, when it can't be written. */
    boolean replace(byte[] list) {
        if (file == null) return false;
        File part = new File(file.getPath() + ".part");
        try {
            java.nio.file.Files.write(part.toPath(), list);
        } catch (IOException e) {
            AppLog.w("Seen list: couldn't put it back");
            return false;
        }
        if (!part.renameTo(file)) return false;
        clear();
        load();
        return true;
    }

    /** No file yet: what was known before this list is copied in once. */
    boolean isNew() {
        return fresh;
    }

    int size() {
        return all.size();
    }

    private static String name(String title) {
        return title.toLowerCase(Locale.ROOT).replace('’', '\'').trim();
    }

    /** What they saw that is this title, or null. The number decides where both have one; else the name, for the same kind. */
    Title match(String kind, long tmdb, String title) {
        String k = kind == null ? "" : kind;
        if (tmdb > 0 && !k.isEmpty()) {
            Title t = byId.get(k + ":" + tmdb);
            if (t != null) return t;
        }
        if (title == null || title.isEmpty()) return null;
        String n = name(title);
        Title t = named(k, tmdb, n);
        int cut = n.indexOf(':');
        if (t != null || cut < 3 || k.equals("movie")) return t;
        t = named("tv", tmdb, n.substring(0, cut).trim());   // Netflix's file cuts a show's own name at its first colon
        return t != null && t.imported && t.tmdb <= 0 ? t : null;
    }

    private Title named(String kind, long tmdb, String name) {
        List<Title> l = byName.get(name);
        for (int i = 0; l != null && i < l.size(); i++) {
            Title t = l.get(i);
            if (!kind.isEmpty() && !t.kind.isEmpty() && !kind.equals(t.kind)) continue;
            if (tmdb <= 0 || t.tmdb <= 0) return t;
        }
        return null;
    }

    /** Adds it, or widens what's kept of it; false when that changed nothing. */
    boolean add(String kind, long tmdb, String title, long first, long last, float part, boolean imported) {
        String clean = title == null ? "" : title.replaceAll("[\\t\\r\\n]+", " ").trim(), k = "movie".equals(kind) || "tv".equals(kind) ? kind : "";
        if (clean.isEmpty()) return false;
        Title t = k.isEmpty() || tmdb <= 0 ? null : byId.get(k + ":" + tmdb);
        if (t == null) t = named(k, tmdb, name(clean));
        if (t == null) {
            t = new Title();
            t.kind = k;
            t.title = clean;
            t.tmdb = Math.max(0, tmdb);
            t.first = first;
            t.last = last;
            t.part = part;
            t.imported = imported;
            index(t);
            return true;
        }
        boolean changed = first < t.first || last > t.last || part > t.part || t.imported && !imported || t.tmdb <= 0 && tmdb > 0 || t.kind.isEmpty() && !k.isEmpty();
        t.first = Math.min(t.first, first);
        t.last = Math.max(t.last, last);
        t.part = Math.max(t.part, part);
        t.imported &= imported;
        if (t.kind.isEmpty()) t.kind = k;
        if (t.tmdb <= 0 && tmdb > 0) t.tmdb = tmdb;
        if (t.tmdb > 0 && !t.kind.isEmpty()) byId.put(t.kind + ":" + t.tmdb, t);
        return changed;
    }

    private void index(Title t) {
        all.add(t);
        if (t.tmdb > 0 && !t.kind.isEmpty()) byId.put(t.kind + ":" + t.tmdb, t);
        String n = name(t.title);
        List<Title> l = byName.get(n);
        if (l == null) byName.put(n, l = new ArrayList<>(1));
        l.add(t);
    }

    void remove(Title t) {
        all.remove(t);
        unlist(t);
    }

    private void unlist(Title t) {
        byId.values().remove(t);
        List<Title> l = byName.get(name(t.title));
        if (l != null) l.remove(t);
    }

    /** Puts back what remove took (Undo). */
    void restore(Title t) {
        if (!all.contains(t)) index(t);
    }

    /** The imported history was cleared: what was only in it goes. */
    boolean dropImported() {
        List<Title> gone = new ArrayList<>();
        for (Iterator<Title> i = all.iterator(); i.hasNext(); ) {
            Title t = i.next();
            if (!t.imported) continue;
            gone.add(t);
            i.remove();
        }
        if (gone.isEmpty()) return false;
        List<Title> left = new ArrayList<>(all);
        clear();
        for (Title t : left) index(t);
        return true;
    }

    void clear() {
        all.clear();
        byId.clear();
        byName.clear();
    }

    // shortcut: the whole file is read and written at once, fine up to some 20,000 titles; append when someone has more.
    private void load() {
        try (BufferedReader in = new BufferedReader(new InputStreamReader(new FileInputStream(file), StandardCharsets.UTF_8))) {
            for (String s; (s = in.readLine()) != null; ) {
                String[] p = s.split("\t", 7);
                if (p.length < 7 || p[6].isEmpty()) continue;
                try {
                    Title t = new Title();
                    t.kind = p[0];
                    t.tmdb = Long.parseLong(p[1]);
                    t.first = Long.parseLong(p[2]);
                    t.last = Long.parseLong(p[3]);
                    t.part = Integer.parseInt(p[4]) / 100f;
                    t.imported = p[5].equals("1");
                    t.title = p[6];
                    index(t);
                } catch (NumberFormatException e) {
                    // a broken line: the rest is still good
                }
            }
        } catch (IOException e) {
            AppLog.w("Seen list: can't read it (" + e.getClass().getSimpleName() + ")");
            //noinspection ResultOfMethodCallIgnored
            file.renameTo(new File(file.getPath() + ".broken"));   // set aside: a save now would wipe it
        }
    }

    void save() {
        if (file == null) return;
        File part = new File(file.getPath() + ".part");
        try (BufferedWriter out = new BufferedWriter(new OutputStreamWriter(new FileOutputStream(part), StandardCharsets.UTF_8))) {
            for (Title t : all) {
                out.write(t.kind + "\t" + t.tmdb + "\t" + t.first + "\t" + t.last + "\t" + Math.round(t.part * 100) + "\t" + (t.imported ? 1 : 0) + "\t" + t.title + "\n");
            }
        } catch (IOException e) {
            AppLog.w("Seen list: couldn't save (" + e.getClass().getSimpleName() + ")");
            return;
        }
        if (!part.renameTo(file)) AppLog.w("Seen list: couldn't save");
    }
}

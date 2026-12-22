package dev.mahit.tv;

import android.content.Context;
import android.content.pm.LauncherApps;
import android.content.pm.ShortcutInfo;
import android.os.Process;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/** Wellmere, the web browser that goes with Welly: it opens on the current profile's own, and its last sites are its Top Shelf. */
final class Wellmere {
    private Wellmere() {}

    static final String PKG = "dev.mahit.wellmere";
    /** The profile's name, on what opens Wellmere and on each site it shares. */
    static final String PROFILE = "profile";

    static boolean is(String pkg) { return PKG.equals(pkg); }

    /**
     * The last sites, newest first. Wellmere keeps them as its app shortcuts, which Android only gives to the home screen
     * (none while Welly isn't it). Never in Kids mode, which has no ratings to go by here.
     */
    static List<Recs.Pick> sites(Context c) {
        List<Recs.Pick> out = new ArrayList<>();
        if (AppLock.kids(c)) return out;
        List<ShortcutInfo> shared = null;
        try {
            shared = c.getSystemService(LauncherApps.class).getShortcuts(new LauncherApps.ShortcutQuery().setPackage(PKG)
                    .setQueryFlags(LauncherApps.ShortcutQuery.FLAG_MATCH_DYNAMIC), Process.myUserHandle());
        } catch (SecurityException | IllegalStateException e) {
            AppLog.w("Wellmere's sites: " + e.getMessage());
        }
        if (shared == null) return out;
        ProfileManager.Profile now = ProfileManager.current(c);
        List<String> names = new ArrayList<>();
        for (ProfileManager.Profile p : ProfileManager.all(c)) names.add(p.name);
        shared = new ArrayList<>(shared);
        Collections.sort(shared, (a, b) -> Integer.compare(a.getRank(), b.getRank()));
        for (ShortcutInfo s : shared) {
            if (s.getExtras() == null || !theirs(s.getExtras().getString(PROFILE), now.name, now.manager(), names)) continue;
            Recs.Pick p = new Recs.Pick();
            p.kind = "site";
            p.title = String.valueOf(s.getShortLabel());
            p.meta = s.getLongLabel() == null ? "" : s.getLongLabel().toString();
            p.app = "wellmere";
            p.pkg = PKG;
            p.link = s.getId();   // its address
            p.detailed = true;
            out.add(p);
        }
        return out;
    }

    /**
     * Whether sites from Wellmere's profile `shared` show for the person using the TV: when it has their name, or, for a
     * manager, when it's nobody's here (Wellmere's first profile is called Personal). Pure, for the test.
     */
    static boolean theirs(String shared, String current, boolean manager, List<String> names) {
        if (shared == null) return false;
        if (shared.equalsIgnoreCase(current)) return true;
        for (String n : names) if (shared.equalsIgnoreCase(n)) return false;
        return manager;
    }
}

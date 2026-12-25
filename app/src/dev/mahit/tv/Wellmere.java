package dev.mahit.tv;

import android.content.Context;
import android.content.pm.LauncherApps;
import android.content.pm.PackageManager;
import android.content.pm.ShortcutInfo;
import android.os.Build;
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

    /** The certificates Wellmere is signed with (SHA-256). Its release key goes here too, once it has one. */
    private static final String[] SIGNED = {"2205C61307AEA194C48AE1CC27541F8D29798182D1FD3B46E13F20D200BB81E4"};

    /** Whether the app that asks Welly something is really Wellmere: by its signature, as any app could take its name. */
    static boolean asks(Context c, String pkg) {
        if (!is(pkg) || Build.VERSION.SDK_INT < 28) return false;
        for (String s : SIGNED) {
            byte[] sha = new byte[32];
            for (int i = 0; i < sha.length; i++) sha[i] = (byte) Integer.parseInt(s.substring(i * 2, i * 2 + 2), 16);
            if (c.getPackageManager().hasSigningCertificate(pkg, sha, PackageManager.CERT_INPUT_SHA256)) return true;
        }
        return false;
    }

    /** A question as Welly takes it: one line, not endless. Null: there's nothing to ask. Pure, for the test. */
    static String question(String words) {
        if (words == null) return null;
        words = words.replaceAll("\\s+", " ").trim();
        return words.isEmpty() ? null : words.substring(0, Math.min(words.length(), 500));
    }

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

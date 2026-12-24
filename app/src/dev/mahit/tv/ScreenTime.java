package dev.mahit.tv;

import android.app.AppOpsManager;
import android.app.usage.UsageEvents;
import android.app.usage.UsageStatsManager;
import android.content.Context;
import android.content.pm.PackageManager;
import android.os.Process;

import java.util.ArrayList;
import java.util.Calendar;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Screen Time (couch-tv 0.13): today's time in each app, from the TV's own usage records. Usage access is an app-op
 * that Welly grants itself through the TV's ADB, only when the row is opened; nothing leaves the TV.
 */
final class ScreenTime {
    private ScreenTime() {}

    static final int TOP = 5;

    static boolean allowed(Context c) {
        AppOpsManager ops = (AppOpsManager) c.getSystemService(Context.APP_OPS_SERVICE);
        if (ops == null) return false;
        @SuppressWarnings("deprecation")
        int mode = ops.checkOpNoThrow(AppOpsManager.OPSTR_GET_USAGE_STATS, Process.myUid(), c.getPackageName());
        return mode == AppOpsManager.MODE_ALLOWED;
    }

    /** Grants usage access through the TV's ADB (blocks: call off the UI thread). */
    static boolean grant(Context c) {
        try (Adb adb = Adb.connect(c, 10_000, null)) {
            adb.shell("appops set " + c.getPackageName() + " GET_USAGE_STATS allow");
        } catch (Exception e) {
            AppLog.w("ScreenTime: grant failed: " + e);
        }
        return allowed(c);
    }

    /** Today's apps, most used first, without Welly itself (the home screen and screensaver). Blocks. */
    static List<Entry> today(Context c) {
        UsageStatsManager usm = (UsageStatsManager) c.getSystemService(Context.USAGE_STATS_SERVICE);
        List<Entry> out = new ArrayList<>();
        if (usm == null) return out;
        Calendar day = Calendar.getInstance();
        day.set(Calendar.HOUR_OF_DAY, 0);
        day.set(Calendar.MINUTE, 0);
        day.set(Calendar.SECOND, 0);
        day.set(Calendar.MILLISECOND, 0);
        long now = System.currentTimeMillis();
        Tally t = new Tally(day.getTimeInMillis());
        UsageEvents events = usm.queryEvents(day.getTimeInMillis() - 86_400_000L, now);   // from yesterday: an app open since before midnight
        UsageEvents.Event e = new UsageEvents.Event();
        while (events != null && events.getNextEvent(e)) t.event(e.getPackageName(), e.getEventType(), e.getTimeStamp());
        PackageManager pm = c.getPackageManager();
        for (Map.Entry<String, Long> m : t.totals(now).entrySet()) {
            if (!counts(m.getKey(), c.getPackageName()) || m.getValue() < 60_000) continue;
            String label = m.getKey();
            try {
                label = pm.getApplicationLabel(pm.getApplicationInfo(m.getKey(), 0)).toString();
            } catch (PackageManager.NameNotFoundException ignored) {
            }
            out.add(new Entry(label, m.getValue()));
        }
        out.sort((a, b) -> Long.compare(b.ms, a.ms));
        return out;
    }

    /** Opened here once, but not in 45 days (0: no record of it, so nothing to say). */
    static boolean idle(long lastUsed, long now) {
        return lastUsed > 0 && now - lastUsed >= 45 * 86_400_000L;
    }

    /** The paid services on this TV that nobody has opened lately, the longest ago first; `ms` is when they last were. Blocks. */
    static List<Entry> unused(Context c) {
        List<Entry> out = new ArrayList<>();
        UsageStatsManager usm = (UsageStatsManager) c.getSystemService(Context.USAGE_STATS_SERVICE);
        if (usm == null) return out;
        long now = System.currentTimeMillis();
        Map<String, android.app.usage.UsageStats> all = usm.queryAndAggregateUsageStats(now - 730 * 86_400_000L, now);
        PackageManager pm = c.getPackageManager();
        for (String pkg : Recs.paidApps()) {
            android.app.usage.UsageStats u = all.get(pkg);
            if (u == null || !idle(u.getLastTimeUsed(), now)) continue;
            try {
                out.add(new Entry(pm.getApplicationLabel(pm.getApplicationInfo(pkg, 0)).toString(), u.getLastTimeUsed()));
            } catch (PackageManager.NameNotFoundException gone) {
                // uninstalled since
            }
        }
        out.sort((a, b) -> Long.compare(a.ms, b.ms));
        return out;
    }

    /** An app someone watches or uses: not Welly itself, nor Android's own prompts ("Allow debugging?", a permission, an install). */
    static boolean counts(String pkg, String own) {
        return !pkg.equals(own) && !pkg.equals("android") && !pkg.equals("com.android.systemui")
                && !pkg.endsWith(".permissioncontroller") && !pkg.endsWith(".packageinstaller");
    }

    static final class Entry {
        final String label;
        final long ms;

        Entry(String label, long ms) {
            this.label = label;
            this.ms = ms;
        }
    }

    /** "2 h 14 min", "12 min", or "Under a minute". */
    static String duration(long ms) {
        long minutes = ms / 60_000;
        if (minutes < 1) return Ui.tr("Under a minute");
        return SleepTimer.duration((int) minutes);
    }

    /**
     * Foreground time per package from resume/pause events (1 = MOVE_TO_FOREGROUND / ACTIVITY_RESUMED,
     * 2 = MOVE_TO_BACKGROUND / ACTIVITY_PAUSED). Events from before `start` only say what was in front then: that counts
     * from `start`. One still in front counts up to now. A shutdown (26) ends what was in front; a start without one (27,
     * a power cut) drops it, since nobody knows when it ended. Pure Java, so tools/ScreenTimeTest runs it.
     */
    static final class Tally {
        private final long start;
        private final Map<String, Long> since = new HashMap<>(), total = new HashMap<>();
        private final java.util.Set<String> seen = new java.util.HashSet<>();

        Tally(long start) {
            this.start = start;
        }

        void event(String pkg, int type, long at) {
            if (type == 26) for (String open : new ArrayList<>(since.keySet())) event(open, 2, at);
            if (type == 27) since.clear();
            if (pkg == null) return;
            if (type == 1) {
                if (!since.containsKey(pkg)) since.put(pkg, at);
            } else if (type == 2) {
                Long from = since.remove(pkg);
                if (from == null && !seen.contains(pkg)) from = start;   // in front since before midnight
                if (from != null) add(pkg, at - Math.max(start, from));
            } else {
                return;
            }
            seen.add(pkg);
        }

        Map<String, Long> totals(long now) {
            Map<String, Long> out = new HashMap<>(total);
            for (Map.Entry<String, Long> s : since.entrySet()) {
                Long t = out.get(s.getKey());
                out.put(s.getKey(), (t == null ? 0 : t) + Math.max(0, now - Math.max(start, s.getValue())));
            }
            return out;
        }

        private void add(String pkg, long ms) {
            if (ms <= 0) return;
            Long t = total.get(pkg);
            total.put(pkg, (t == null ? 0 : t) + ms);
        }
    }
}

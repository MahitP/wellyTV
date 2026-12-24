package dev.mahit.tv;

import java.util.Map;

/** Screen Time's tally: foreground time per app from resume (1) and pause (2) events. */
public final class ScreenTimeTest {
    private static int checks;

    private static void check(boolean value, String message) {
        checks++;
        if (!value) throw new AssertionError(message);
    }

    private static long of(Map<String, Long> m, String pkg) {
        Long v = m.get(pkg);
        return v == null ? 0 : v;
    }

    public static void main(String[] args) {
        for (String p : new String[] {"com.android.systemui", "android", "com.google.android.permissioncontroller", "com.google.android.packageinstaller", "dev.mahit.tv"}) {
            if (ScreenTime.counts(p, "dev.mahit.tv")) throw new AssertionError(p + " isn't watching");
        }
        if (!ScreenTime.counts("com.netflix.ninja", "dev.mahit.tv") || !ScreenTime.counts("com.tcl.tv", "dev.mahit.tv")) throw new AssertionError("apps count");
        ScreenTime.Tally t = new ScreenTime.Tally(1000);
        t.event("yt", 1, 2000);
        t.event("yt", 2, 5000);
        t.event("nf", 1, 5000);
        t.event("nf", 2, 9000);
        t.event("yt", 1, 9000);
        t.event("yt", 2, 10000);
        Map<String, Long> m = t.totals(20000);
        check(of(m, "yt") == 4000, "two YouTube sessions add up: " + of(m, "yt"));
        check(of(m, "nf") == 4000, "Netflix once");

        ScreenTime.Tally open = new ScreenTime.Tally(1000);
        open.event("plex", 1, 3000);
        check(of(open.totals(8000), "plex") == 5000, "still in front counts to now");

        ScreenTime.Tally midnight = new ScreenTime.Tally(1000);
        midnight.event("tv", 2, 4000);
        check(of(midnight.totals(9000), "tv") == 3000, "in front at midnight counts from the start of the day");

        ScreenTime.Tally twice = new ScreenTime.Tally(1000);
        twice.event("a", 1, 2000);
        twice.event("a", 1, 3000);   // a second activity of the same app resumes
        twice.event("a", 2, 6000);
        twice.event("a", 2, 7000);   // its stray pause adds nothing
        check(of(twice.totals(9000), "a") == 4000, "nested resumes count once: " + of(twice.totals(9000), "a"));

        ScreenTime.Tally other = new ScreenTime.Tally(1000);
        other.event("x", 7, 2000);
        other.event(null, 1, 2000);
        check(other.totals(9000).isEmpty(), "other events and no package are ignored");

        ScreenTime.Tally late = new ScreenTime.Tally(1000);
        late.event("nf", 1, 400);   // opened before midnight, never left
        check(of(late.totals(5000), "nf") == 4000, "still in front since yesterday counts from the start of the day: " + of(late.totals(5000), "nf"));
        ScreenTime.Tally eve = new ScreenTime.Tally(1000);
        eve.event("nf", 1, 200);
        eve.event("nf", 2, 800);
        check(eve.totals(5000).isEmpty(), "watched and left yesterday: not today");
        eve.event("nf", 2, 1500);
        check(eve.totals(5000).isEmpty(), "its stray pause today adds nothing");

        ScreenTime.Tally cut = new ScreenTime.Tally(1000);
        cut.event("yt", 1, 2000);
        cut.event("android", 26, 3000);   // the TV shut down with the app in front, no pause
        cut.event("android", 27, 9000);
        cut.event("yt", 1, 9500);
        check(of(cut.totals(10000), "yt") == 1500, "off time isn't screen time: " + of(cut.totals(10000), "yt"));
        ScreenTime.Tally lost = new ScreenTime.Tally(1000);
        lost.event("yt", 1, 2000);
        lost.event("android", 27, 9000);   // the power went: only the start is recorded
        check(of(lost.totals(10000), "yt") == 0, "a power cut: what can't be known isn't counted");

        long day = 86_400_000L, now = 400 * day;
        check(ScreenTime.idle(now - 45 * day, now) && ScreenTime.idle(now - 300 * day, now), "not opened in 45 days");
        check(!ScreenTime.idle(now - 44 * day, now) && !ScreenTime.idle(now, now), "opened lately");
        check(!ScreenTime.idle(0, now), "never opened, or no record: nothing to say");

        System.out.println("ScreenTimeTest: " + checks + " checks passed");
    }
}

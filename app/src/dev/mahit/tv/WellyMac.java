package dev.mahit.tv;

import android.content.ContentProviderClient;
import android.content.Context;
import android.net.Uri;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.os.Parcel;
import android.os.ResultReceiver;

/**
 * Welly here asks the Welly in Wellmere on the person's Mac, which has the whole web and the sites they're signed in to.
 * The question goes through Wellmere on this TV, sealed, and the answer comes by itself, sometimes minutes later, on a
 * card. It's words from the web, perhaps private ones: it's shown to whoever asked, and never kept or given to a brain.
 * One question at a time. Everything but the call itself is on the UI thread.
 */
final class WellyMac {
    interface Listener {
        /** The card changed; `done` once, when it's over. */
        void onMac(WellyCards.Card card, boolean done);
    }

    private static final String THERE = "content://dev.mahit.wellmere.welly";
    private final Context context;
    private final Handler main = new Handler(Looper.getMainLooper());
    private volatile WellyCards.Card card;   // the one on its way, or the last one while nobody has seen it
    Listener listener;

    WellyMac(Context c) {
        context = c;
    }

    boolean busy() {
        WellyCards.Card c = card;
        return c != null && c.live;
    }

    /** The question's card, for the answer it belongs with. Any thread. */
    WellyCards.Card ask(String question) {
        WellyCards.Card c = new WellyCards.Card();
        c.type = WellyCards.MAC;
        c.live = true;
        c.title = question;
        c.status = Ui.tr("Asking your Mac…");
        card = c;
        Bundle b = new Bundle();
        b.putString("question", question);
        b.putParcelable("heard", plain(new ResultReceiver(main) {
            @Override protected void onReceiveResult(int code, Bundle d) {
                if (!c.live || d == null) return;
                c.status = doing(d.getString("step", ""), d.getString("site", ""));
                tell(c, false);
            }
        }));
        new Thread(() -> {
            Bundle said = call("mac", b);
            main.post(() -> {
                if (!c.live) return;
                c.live = false;
                String end = said == null ? "" : said.getString("end", ""), words = said == null ? "" : said.getString("said", "").trim();
                boolean spoke = !words.isEmpty() && (end.equals("yes") || end.equals("failed"));
                c.meta = spoke ? words : ended(end);
                c.status = spoke && said.getBoolean("missed") ? Ui.tr("Something needed a yes on your Mac, so that part wasn’t done.") : "";
                tell(c, true);
            });
        }, "welly-mac").start();
        return c;
    }

    /** OK on the card, or another person's turn: the Mac stops too. */
    void stop() {
        WellyCards.Card c = card;
        if (c == null) return;
        card = null;
        if (!c.live) return;
        c.live = false;
        c.meta = Ui.tr("Stopped.");
        c.status = "";
        new Thread(() -> call("stop", new Bundle()), "welly-mac-stop").start();
    }

    /** The card a new answer still has to show: one on its way, or one that came while something else was on screen. */
    WellyCards.Card waiting() {
        WellyCards.Card c = card;
        if (c != null && !c.live) card = null;
        return c;
    }

    private void tell(WellyCards.Card c, boolean done) {
        if (listener != null) listener.onMac(c, done);
    }

    /** Null: no answer. Unstable, so Android doesn't stop the home screen if Wellmere stops meanwhile. */
    private Bundle call(String method, Bundle b) {
        try (ContentProviderClient w = context.getContentResolver().acquireUnstableContentProviderClient(Uri.parse(THERE))) {
            return w == null ? null : w.call(method, null, b);
        } catch (Exception e) {
            AppLog.w("Welly on the Mac: " + e.getClass().getSimpleName());
            return null;
        }
    }

    /** Wellmere doesn't know a class of ours, so it gets Android's own. */
    private static ResultReceiver plain(ResultReceiver r) {
        Parcel p = Parcel.obtain();
        r.writeToParcel(p, 0);
        p.setDataPosition(0);
        ResultReceiver out = ResultReceiver.CREATOR.createFromParcel(p);
        p.recycle();
        return out;
    }

    private static String doing(String step, String site) {
        if (step.equals("ask")) return Ui.tr("Waiting for a yes on your Mac…");
        return Ui.tr("Looking on your Mac…") + (site.isEmpty() ? "" : "  ·  " + site);
    }

    /** Why there's no answer (the ends of Wellmere's WellyTV.swift and Sync.kt). */
    private static String ended(String end) {
        switch (end) {
            case "no": return Ui.tr("Someone at your Mac said no.");
            case "nobody": return Ui.tr("Nobody at your Mac said yes. Try again when you’re next to it.");
            case "busy": return Ui.tr("Your Mac is still on another question.");
            case "off": return Ui.tr("Welly is off on your Mac. Turn it on there, in Wellmere’s settings.");
            case "late": return Ui.tr("That took too long, so your Mac stopped.");
            case "away": case "closed": return Ui.tr("Wellmere isn’t open on your Mac, or it needs an update.");
            case "none": return Ui.tr("Wellmere on this TV isn’t linked to your Mac yet. Open it here and sign in to your Welly Account.");
            case "lost": return Ui.tr("I lost touch with your Mac. Try again.");
            case "stopped": return Ui.tr("Stopped.");
            default: return Ui.tr("That didn’t work.");
        }
    }
}

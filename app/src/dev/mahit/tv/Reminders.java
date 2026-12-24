package dev.mahit.tv;

import android.accessibilityservice.AccessibilityService;
import android.app.AlarmManager;
import android.app.PendingIntent;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.PixelFormat;
import android.graphics.RectF;
import android.text.TextUtils;
import android.util.DisplayMetrics;
import android.view.Choreographer;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.View;
import android.view.WindowManager;

import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Calendar;
import java.util.List;
import java.util.Locale;
import java.util.TimeZone;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Reminders said to Welly ("remind me in 20 minutes to check the oven", "at 8 pm to take out the trash"), the idea of
 * couch-tv's mic reminders. They're kept in one small file in the app's files, read by every process: :home (Welly and
 * the dynamic dot) and :keys (the pop-up). One exact alarm, for the earliest, wakes `Alarm` in :keys, which shows the
 * pop-up over any app with the key service's own window (as KeysOverlay's volume): OK is done, Back snoozes 10 minutes.
 */
public final class Reminders {
    private Reminders() {}

    static final String ACTION = HomeMode.PKG + ".REMIND";
    private static final String GONE = "gone";
    private static final String FILE = "reminders.txt";
    static final long SNOOZE_MS = 10 * 60_000L;
    static final int MOST = 20;

    // MARK: - The plan (pure: no Android, tools/RemindersTest.java)

    /** One reminder: when (epoch ms) and what. */
    static final class Item {
        long due;
        final String text;

        Item(long due, String text) {
            this.due = due;
            this.text = text;
        }
    }

    static final class Plan {
        private Plan() {}

        private static final Pattern IN = Pattern.compile(
                "(?:\\bin )?\\b(\\d+(?:\\.\\d+)?(?: and a half)?|half an?|(?:a )?quarter of an?|an?)\\s*(?<=[ \\d])(days?|hours?|hrs?|h|minutes?|mins?|m)\\b( and a half)?");
        private static final Pattern AT = Pattern.compile(
                "\\b(?:(half|a quarter|quarter|\\d{1,2})(?: minutes?| mins?)? (past|after|to|before|till) )?(\\d{1,2})(?:(?:[:.]| )(\\d{2}))?(?: ?(am|pm))?\\b(?: o'?clock)?");
        private static final String[] DAYS = {"sunday", "monday", "tuesday", "wednesday", "thursday", "friday", "saturday"};
        private static final Pattern DAY = Pattern.compile("\\b(?:on )?(?:this )?(" + String.join("|", DAYS) + ")\\b");
        private static final String[] ONES = {"zero", "one", "two", "three", "four", "five", "six", "seven", "eight", "nine", "ten", "eleven", "twelve",
                "thirteen", "fourteen", "fifteen", "sixteen", "seventeen", "eighteen", "nineteen"};
        private static final String[] TENS = {"twenty", "thirty", "forty", "fifty", "sixty", "seventy", "eighty", "ninety"};

        /**
         * When a phrase means, after `now`, or −1: "in 20 minutes", "in an hour and a half", "in twenty-one minutes", "at 8 pm", "20:15",
         * "at quarter to 10", "noon", "tonight at 12" (midnight), "tomorrow at 9 am", "Friday at 8 pm", "in 2 days at 9 am". A clock
         * time without am or pm is the next one of the two; one that has passed today is tomorrow. At most a week ahead. A word it
         * doesn't know is −1 too: a reminder at the wrong time is worse than being asked again.
         */
        static long when(String phrase, long now, TimeZone tz) {
            if (phrase == null) return -1;
            String p = " " + digits(phrase.toLowerCase(Locale.ROOT).replace("a.m.", "am").replace("p.m.", "pm").replaceAll("[,!?]", " ")
                    .replaceAll("(\\d)(am|pm)\\b", "$1 $2").replaceAll("\\s+", " ").trim()) + " ";
            double minutes = 0;
            int days = -1;
            boolean any = false;
            Matcher m = IN.matcher(p);
            StringBuffer rest = new StringBuffer();
            while (m.find()) {
                double n = amount(m.group(1)) + (m.group(3) != null ? 0.5 : 0);
                char unit = m.group(2).charAt(0);
                if (unit == 'd' && n == Math.rint(n)) days = Math.max(days, 0) + (int) n;
                else {
                    any = true;
                    minutes += n * (unit == 'd' ? 1440 : unit == 'h' ? 60 : 1);
                }
                m.appendReplacement(rest, " ");
            }
            p = m.appendTail(rest).toString();
            if (any || days >= 0 && nothing(p)) {
                minutes += Math.max(0, days) * 1440;
                return !nothing(p) || minutes < 1 || minutes > 7 * 24 * 60 ? -1 : now + Math.round(minutes * 60_000);
            }

            Calendar today = Calendar.getInstance(tz, Locale.ROOT);
            today.setTimeInMillis(now);
            boolean named = false;
            m = DAY.matcher(p);
            if (days < 0 && m.find()) {
                named = true;
                days = (Arrays.asList(DAYS).indexOf(m.group(1)) + 8 - today.get(Calendar.DAY_OF_WEEK)) % 7;
                p = m.replaceFirst(" ");
            }
            if (days < 0 && p.contains(" tomorrow ")) {
                days = 1;
                p = p.replace(" tomorrow ", " ");
            }
            boolean late = p.contains(" tonight ") || p.contains(" night "), evening = late || p.contains(" evening "), morning = p.contains(" morning "),
                    afternoon = p.contains(" afternoon ");
            p = p.replaceAll(" (?:in the |this )?(?:evening|morning|afternoon)(?= )", " ").replaceAll(" (?:tonight|today|at night|night)(?= )", " ");
            p = p.replaceAll(" (?:noon|midday)(?= )", " 12 pm").replaceAll(" midnight(?= )", " 12 am");
            m = AT.matcher(p);
            if (!m.find()) return -1;
            int hour = Integer.parseInt(m.group(3)), minute = m.group(4) == null ? 0 : Integer.parseInt(m.group(4));
            String half = m.group(5), off = m.group(1);
            if (!nothing(p.substring(0, m.start()) + " " + p.substring(m.end())) || off != null && m.group(4) != null) return -1;
            if (half == null && hour <= 12) half = morning || late && (hour == 12 || hour <= 4) ? "am" : evening || afternoon ? "pm" : null;
            if (minute > 59 || hour > 23 || half != null && (hour < 1 || hour > 12)) return -1;
            int shift = off == null ? 0 : off.equals("half") ? 30 : off.contains("quarter") ? 15 : Integer.parseInt(off);
            if (off != null && m.group(2).matches("to|before|till")) shift = -shift;
            int[] hours;
            if (half != null) hours = new int[] {hour % 12 + (half.equals("pm") ? 12 : 0)};
            else if (hour == 0 || hour > 12) hours = new int[] {hour};
            else hours = new int[] {hour % 12, hour % 12 + 12};   // "at 8": 8 am or 8 pm, whichever comes first
            boolean after = late && !morning && half != null && half.equals("am") && days > 0;   // "tomorrow night at 12"
            int first = Math.max(days, 0) + (after ? 1 : 0), step = named ? 7 : 1, last = days < 0 ? 1 : named && days == 0 ? 7 : first;
            long best = -1;
            for (int day = first; day <= last && best < 0; day += step) {
                for (int h : hours) {
                    Calendar d = (Calendar) today.clone();
                    d.add(Calendar.DAY_OF_YEAR, day);
                    d.set(Calendar.HOUR_OF_DAY, h);
                    d.set(Calendar.MINUTE, minute + shift);
                    d.set(Calendar.SECOND, 0);
                    d.set(Calendar.MILLISECOND, 0);
                    long t = d.getTimeInMillis();
                    if (t > now && (best < 0 || t < best)) best = t;
                }
            }
            return best;
        }

        /** Only words that say nothing about when. */
        private static boolean nothing(String rest) {
            return rest.trim().matches("(?:(?:at|on|in|by|around|about|and|from now|sharp|please)(?: +|$))*");
        }

        /** "twenty-one", "eight thirty", "two" → digits; "one" too. */
        private static String digits(String p) {
            for (int t = 0; t < TENS.length; t++) {
                for (int o = 1; o <= 9; o++) p = p.replaceAll("\\b" + TENS[t] + "[- ]" + ONES[o] + "\\b", String.valueOf(20 + t * 10 + o));
                p = p.replaceAll("\\b" + TENS[t] + "\\b", String.valueOf(20 + t * 10));
            }
            for (int o = 0; o < ONES.length; o++) p = p.replaceAll("\\b" + ONES[o] + "\\b", String.valueOf(o));
            return p;
        }

        private static double amount(String s) {
            if (s.startsWith("half")) return 0.5;
            if (s.contains("quarter")) return 0.25;
            if (!Character.isDigit(s.charAt(0))) return 1;   // a, an
            return Double.parseDouble(s.split(" ")[0]) + (s.contains("half") ? 0.5 : 0);
        }

        /** The file's lines, "due\ttext", into reminders (a broken line is skipped). */
        static List<Item> parse(String file) {
            List<Item> items = new ArrayList<>();
            if (file == null) return items;
            for (String line : file.split("\n")) {
                int tab = line.indexOf('\t');
                if (tab <= 0) continue;
                try {
                    items.add(new Item(Long.parseLong(line.substring(0, tab)), line.substring(tab + 1)));
                } catch (NumberFormatException ignored) {
                }
            }
            return items;
        }

        static String format(List<Item> items) {
            StringBuilder s = new StringBuilder();
            for (Item i : items) s.append(i.due).append('\t').append(clean(i.text)).append('\n');
            return s.toString();
        }

        /** What the pop-up says: one line, no tabs, at most 120 characters. */
        static String clean(String text) {
            String t = text == null ? "" : text.replaceAll("[\\t\\r\\n]+", " ").trim();
            return t.length() > 120 ? t.substring(0, 120).trim() : t;
        }

        /** The earliest, or null. */
        static Item next(List<Item> items) {
            Item best = null;
            for (Item i : items) if (best == null || i.due < best.due) best = i;
            return best;
        }

        static boolean has(List<Item> items, Item one) {
            for (Item i : items) if (i.due == one.due && i.text.equals(one.text)) return true;
            return false;
        }

        /** Removes those whose text has `words` in it ("oven"), or all for "all" or nothing; how many went. */
        static int cancel(List<Item> items, String words) {
            String w = words == null ? "" : words.trim().toLowerCase(Locale.ROOT);
            int before = items.size();
            if (w.isEmpty() || w.equals("all") || w.equals("everything")) items.clear();
            else for (int i = items.size() - 1; i >= 0; i--) if (items.get(i).text.toLowerCase(Locale.ROOT).contains(w)) items.remove(i);
            return before - items.size();
        }
    }

    // MARK: - The file (every process)

    private static File file(Context c) {
        return new File(c.getFilesDir(), FILE);
    }

    static synchronized List<Item> read(Context c) {
        File f = file(c);
        try {
            return Plan.parse(f.exists() ? new String(Files.readAllBytes(f.toPath()), StandardCharsets.UTF_8) : "");
        } catch (IOException e) {
            AppLog.w("Reminders: " + e.getMessage());
            return new ArrayList<>();
        }
    }

    /** When the file last changed (the dot reads it again only then). */
    static long changed(Context c) {
        return file(c).lastModified();
    }

    /** Reads the list, lets `change` change it and writes it back, under SharedFiles' lock (:home and :keys both do). */
    static void update(Context c, java.util.function.Consumer<List<Item>> change) {
        SharedFiles.locked(c, FILE, () -> {
            List<Item> items = read(c);
            int were = items.size();
            change.accept(items);
            write(c, items);
            if (items.size() < were) c.sendBroadcast(new Intent(ACTION).setClass(c, Alarm.class).putExtra(GONE, true));   // the pop-up is in :keys
        });
    }

    /** Writes the list (a whole new file, renamed over the old) and sets the alarm for the earliest; through update. */
    private static synchronized void write(Context c, List<Item> items) {
        File f = file(c), tmp = new File(c.getFilesDir(), FILE + ".tmp");
        try (FileOutputStream out = new FileOutputStream(tmp)) {
            out.write(Plan.format(items).getBytes(StandardCharsets.UTF_8));
        } catch (IOException e) {
            AppLog.w("Reminders: " + e.getMessage());
            return;
        }
        if (!tmp.renameTo(f)) AppLog.w("Reminders: couldn't save");
        schedule(c, items);
        Runnable r = onChange;
        if (r != null) r.run();
    }

    /** The home screen's dot, while it shows (in :home): told at once when Welly sets or cancels one. */
    static volatile Runnable onChange;

    static void schedule(Context c) {
        schedule(c, read(c));
    }

    private static void schedule(Context c, List<Item> items) {
        AlarmManager am = c.getSystemService(AlarmManager.class);
        Intent i = new Intent(ACTION).setClass(c, Alarm.class);
        PendingIntent alarm = PendingIntent.getBroadcast(c, 0, i, PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
        Item next = Plan.next(items);
        if (next == null) {
            am.cancel(alarm);
            return;
        }
        long at = Math.max(next.due, System.currentTimeMillis() + 1000);
        try {
            am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, alarm);
        } catch (SecurityException e) {   // exact alarms refused: within a minute
            am.setWindow(AlarmManager.RTC_WAKEUP, at, 60_000, alarm);
        }
    }

    // MARK: - The pop-up (:keys)

    /** The alarm, in :keys (the manifest puts it there): the pop-up, if the key service runs there. */
    public static final class Alarm extends BroadcastReceiver {
        @Override public void onReceive(Context context, Intent intent) {
            if (intent.getBooleanExtra(GONE, false)) RemoteKeys.reminderGone();
            else RemoteKeys.reminderDue();
        }
    }

    /** The key service's window over any app: the reminder that's due, until OK or Back. */
    static final class Popup {
        private final AccessibilityService service;
        private final WindowManager wm;
        private Card card;
        private Item showing;

        Popup(AccessibilityService service) {
            this.service = service;
            wm = (WindowManager) service.getSystemService(Context.WINDOW_SERVICE);
        }

        /** Shows the earliest reminder that's due, if any and none shows; sets the alarm for the next. */
        void check() {
            if (showing != null) return;
            List<Item> items = read(service);
            Item next = Plan.next(items);
            if (next == null || next.due > System.currentTimeMillis() + 1000) {
                schedule(service, items);
                return;
            }
            if (card == null && !add()) return;
            showing = next;
            card.show(next.text);
            Inbox.add(service, Ui.trf("Reminder: {text}", "text", next.text));
            AppLog.w("Reminder shown");
        }

        /** Cancelled elsewhere (Welly, Claude, the phone) while it shows: it goes too. */
        void drop() {
            if (showing == null || Plan.has(read(service), showing)) return;
            showing = null;
            card.hide();
            card.postDelayed(this::check, 600);
        }

        /** OK (done) or Back (again in 10 minutes), while it shows: true when the key was the pop-up's. */
        boolean key(KeyEvent e) {
            if (showing == null) return false;
            int code = e.getKeyCode();
            boolean ok = code == KeyEvent.KEYCODE_DPAD_CENTER || code == KeyEvent.KEYCODE_ENTER || code == KeyEvent.KEYCODE_NUMPAD_ENTER;
            if (!ok && code != KeyEvent.KEYCODE_BACK) return false;
            if (e.getAction() != KeyEvent.ACTION_UP) return true;
            final Item done = showing;
            showing = null;
            card.hide();
            update(service, items -> {
                for (int i = items.size() - 1; i >= 0; i--) {
                    Item it = items.get(i);
                    if (it.due != done.due || !it.text.equals(done.text)) continue;
                    if (ok) items.remove(i); else it.due = System.currentTimeMillis() + SNOOZE_MS;
                    break;
                }
            });
            card.postDelayed(this::check, 600);   // another that's due too: after this one has gone
            return true;
        }

        private boolean add() {
            try {
                DisplayMetrics m = new DisplayMetrics();
                wm.getDefaultDisplay().getRealMetrics(m);
                float k = m.widthPixels / 1920f;
                Ui.init(service);   // its own process: the app's font isn't loaded here yet
                Card c = new Card(service, k);
                WindowManager.LayoutParams p = new WindowManager.LayoutParams(Math.round(Card.W * k), Math.round(Card.H * k),
                        WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY, WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE
                        | WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE | WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
                        PixelFormat.TRANSLUCENT);
                p.gravity = Gravity.TOP | Gravity.CENTER_HORIZONTAL;
                p.y = Math.round(Ui.SAFE_Y * k);
                wm.addView(Rtl.mirror(c), p);
                card = c;
                return true;
            } catch (RuntimeException e) {
                AppLog.w("Reminder pop-up: " + e.getMessage());
                return false;
            }
        }

        void gone() {
            if (card != null) {
                try {
                    wm.removeView(card);
                } catch (RuntimeException ignored) {
                }
            }
            card = null;
            showing = null;
        }
    }

    /**
     * The card: Liquid Glass as the volume shows it over apps (smoke with a rim: there's no backdrop to read), the bell,
     * "Reminder" and what was said, and what OK and Back do. It drops in from the top on SHEET_OPEN and leaves on
     * SHEET_CLOSE.
     */
    private static final class Card extends View implements Choreographer.FrameCallback {
        static final float W = 880, H = 196, R = 44;
        private final float k;
        private final Spring appear = new Spring(Spring.SHEET_OPEN, 0);
        private final Paint plate = new Paint(Paint.ANTI_ALIAS_FLAG), rim = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint label, title, hint;
        private final RectF box = new RectF();
        private String text = "", fit = "", hints = "";
        private boolean posted, leaving, night = true;
        private long lastNanos;

        Card(Context c, float k) {
            super(c);
            this.k = k;
            setVisibility(GONE);
            label = Ui.text(Ui.semibold, Ui.MIN_TEXT * k, 0xB3FFFFFF);
            title = Ui.text(Ui.displaySemibold, 38 * k, 0xFFFFFFFF);
            hint = Ui.text(Ui.medium, Ui.MIN_TEXT * k, 0x99FFFFFF);
            rim.setStyle(Paint.Style.STROKE);
            rim.setStrokeWidth(1.5f * k);
            Symbols.warm(c, "bell", 40 * k);
        }

        void show(String what) {
            text = what;
            Prefs.reload();   // :keys keeps the values it first read; the Theme may have changed since
            Rtl.mirror(this);   // and the language
            night = HomeData.darkNow(getContext());   // over apps too, the home screen's day or night
            fit = TextUtils.ellipsize(what, new android.text.TextPaint(title), (W - 200) * k, TextUtils.TruncateAt.END).toString();
            hints = Ui.tr("OK: Done") + "     " + Ui.trf("Back: Again in {time}", "time", SleepTimer.duration((int) (SNOOZE_MS / 60_000)));
            setContentDescription(Ui.tr("Reminder") + ", " + what);
            announceForAccessibility(Ui.tr("Reminder") + ", " + what);
            leaving = false;
            if (getVisibility() != VISIBLE) {
                appear.snap(0);
                setVisibility(VISIBLE);
            }
            appear.tune(Spring.SHEET_OPEN);
            appear.target = 1;
            wake();
        }

        void hide() {
            leaving = true;
            appear.tune(Spring.SHEET_CLOSE);
            appear.target = 0;
            wake();
        }

        private void wake() {
            if (posted || getVisibility() != VISIBLE) return;
            posted = true;
            lastNanos = 0;
            Choreographer.getInstance().postFrameCallback(this);
        }

        @Override public void doFrame(long frameTimeNanos) {
            posted = false;
            float dt = lastNanos == 0 ? 1 / 60f : Math.min(1 / 30f, (frameTimeNanos - lastNanos) / 1e9f);
            lastNanos = frameTimeNanos;
            boolean moving = appear.step(dt);
            invalidate();
            if (leaving && (appear.settled() || appear.value <= 0.004f)) {
                leaving = false;
                setVisibility(GONE);
                return;
            }
            if (moving) {
                posted = true;
                Choreographer.getInstance().postFrameCallback(this);
            }
        }

        @Override protected void onDraw(Canvas c) {
            float v = Ui.clamp(appear.value);
            if (v <= 0.004f) return;
            float drop = (1 - appear.value) * -40 * k, inset = 6 * k;
            box.set(inset, inset + drop, getWidth() - inset, getHeight() - inset + drop);
            float r = R * k;
            plate.setColor(Ui.alpha(night ? 0xFF2A2A30 : 0xFFF6F7FA, (night ? 0.86f : 0.95f) * v));
            c.drawRoundRect(box, r, r, plate);
            rim.setColor(Ui.alpha(0xFFFFFFFF, (night ? 0.24f : 0.7f) * v));
            c.drawRoundRect(box, r, r, rim);
            float cx = box.left + 82 * k, cy = box.centerY();
            plate.setColor(Ui.alpha(0xFFFF9F0A, v));   // the bell on Reminders' orange, as a notification's icon
            c.drawCircle(cx, cy, 40 * k, plate);
            Symbols.draw(getContext(), c, "bell", cx, cy, 40 * k, Ui.alpha(0xFFFFFFFF, v));
            float tx = box.left + 150 * k;
            int ink = night ? 0xFFFFFFFF : 0xFF1C1C1E;
            label.setColor(Ui.alpha(ink, 0.7f * v));
            Rtl.text(c, Ui.tr("Reminder"), tx, box.top + 58 * k, label);
            title.setColor(Ui.alpha(ink, v));
            Rtl.text(c, fit, tx, box.top + 108 * k, title);
            hint.setColor(Ui.alpha(ink, 0.6f * v));
            Rtl.text(c, hints, tx, box.top + 152 * k, hint);
        }
    }
}

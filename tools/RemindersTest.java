package dev.mahit.tv;

import java.util.ArrayList;
import java.util.Calendar;
import java.util.List;
import java.util.Locale;
import java.util.TimeZone;

/** Reminders said to Welly: when a phrase means, and the list kept in reminders.txt. */
public final class RemindersTest {
    private static int checks;
    private static final TimeZone TZ = TimeZone.getTimeZone("America/New_York");

    private static void check(boolean value, String message) {
        checks++;
        if (!value) throw new AssertionError(message);
    }

    /** 2026-12-07 at h:m in New York. */
    private static long at(int day, int h, int m) {
        Calendar c = Calendar.getInstance(TZ, Locale.ROOT);
        c.clear();
        c.set(2026, Calendar.DECEMBER, day, h, m, 0);
        return c.getTimeInMillis();
    }

    private static void is(String phrase, long now, long want) {
        long got = Reminders.Plan.when(phrase, now, TZ);
        check(got == want, "\"" + phrase + "\": " + got + ", want " + want);
    }

    public static void main(String[] args) {
        long now = at(7, 17, 30);   // 5:30 pm
        is("in 20 minutes", now, now + 20 * 60_000L);
        is("20 min", now, now + 20 * 60_000L);
        is("in an hour", now, now + 60 * 60_000L);
        is("in half an hour", now, now + 30 * 60_000L);
        is("in an hour and a half", now, now + 90 * 60_000L);
        is("in 1 h 30 min", now, now + 90 * 60_000L);
        is("in 1.5 hours", now, now + 90 * 60_000L);
        is("in a quarter of an hour", now, now + 15 * 60_000L);
        is("at 8 pm", now, at(7, 20, 0));
        is("at 8:15 p.m.", now, at(7, 20, 15));
        is("8pm", now, at(7, 20, 0));
        is("at 8", now, at(7, 20, 0));            // 8 am has passed: 8 pm, not tomorrow morning
        is("at 5", now, at(8, 5, 0));             // both passed: 5 am tomorrow
        is("20:15", now, at(7, 20, 15));
        is("at 9 am", now, at(8, 9, 0));          // passed today: tomorrow
        is("tomorrow at 9 am", now, at(8, 9, 0));
        is("tomorrow at 8", now, at(8, 8, 0));
        is("tonight at 11", now, at(7, 23, 0));
        is("at noon", now, at(8, 12, 0));
        is("at midnight", now, at(8, 0, 0));
        is("at 5:31 pm", now, at(7, 17, 31));
        is("at 5:30 pm", now, at(8, 17, 30));     // exactly now is past
        is("at 25", now, -1);
        is("at 13 pm", now, -1);
        is("at 8:75", now, -1);
        is("in 0 minutes", now, -1);
        is("in 2 days", now, now + 2 * 1440 * 60_000L);
        is("in 8 days", now, -1);
        is("in 200 hours", now, -1);              // more than a week
        is("soon", now, -1);
        // Monday the 7th, as people say it
        is("tonight at 12", now, at(8, 0, 0));
        is("tonight at 12:30", now, at(8, 0, 30));
        is("tonight at 1", now, at(8, 1, 0));
        is("at half past 10", now, at(7, 22, 30));
        is("at quarter to 10", now, at(7, 21, 45));
        is("at a quarter past eight pm", now, at(7, 20, 15));
        is("at ten to nine", now, at(7, 20, 50));
        is("at eight thirty", now, at(7, 20, 30));
        is("friday at 8 pm", now, at(11, 20, 0));
        is("on Friday at 8 pm", now, at(11, 20, 0));
        is("at 8 pm on friday", now, at(11, 20, 0));
        is("monday at 8 pm", now, at(7, 20, 0));
        is("monday at 9 am", now, at(14, 9, 0));
        is("in 2 days at 9 am", now, at(9, 9, 0));
        is("in twenty minutes", now, now + 20 * 60_000L);
        is("in twenty-one minutes", now, now + 21 * 60_000L);
        is("in forty five minutes", now, now + 45 * 60_000L);
        is("in two hours", now, now + 120 * 60_000L);
        is("in an hour and twenty minutes", now, now + 80 * 60_000L);
        is("in two and a half hours", now, now + 150 * 60_000L);
        is("tomorrow at 9 in the morning", now, at(8, 9, 0));
        is("at 7 in the evening", now, at(7, 19, 0));
        is("at 8 o'clock", now, at(7, 20, 0));
        is("tomorrow", now, -1);
        is("friday", now, -1);
        is("next friday at 8 pm", now, -1);       // this week's or the one after: Welly asks
        is("2 at 8", now, -1);
        is("the store at 8", now, -1);
        is("", now, -1);
        is(null, now, -1);

        // The list: what the file keeps, the earliest, and cancelling by words.
        List<Reminders.Item> items = new ArrayList<>();
        items.add(new Reminders.Item(300, "take out the trash"));
        items.add(new Reminders.Item(100, "check the\toven\n"));
        items.add(new Reminders.Item(200, "call Mom"));
        List<Reminders.Item> back = Reminders.Plan.parse(Reminders.Plan.format(items) + "junk\nx\ty\n");
        check(back.size() == 3, "three come back, broken lines skipped: " + back.size());
        check(back.get(1).text.equals("check the oven"), "tabs and newlines become spaces: " + back.get(1).text);
        check(Reminders.Plan.next(back).due == 100, "the earliest is next");
        check(Reminders.Plan.next(new ArrayList<>()) == null, "none: null");
        check(Reminders.Plan.has(back, new Reminders.Item(back.get(0).due, back.get(0).text)) && !Reminders.Plan.has(back, new Reminders.Item(1, "gone")), "still on the list");
        check(Reminders.Plan.cancel(back, "OVEN") == 1 && back.size() == 2, "cancel by a word, any case");
        check(Reminders.Plan.cancel(back, "nothing like it") == 0, "no match: none go");
        check(Reminders.Plan.cancel(back, "all") == 2 && back.isEmpty(), "all");
        String longer = new String(new char[300]).replace('\0', 'a');
        check(Reminders.Plan.clean(longer).length() == 120, "at most 120 characters");

        System.out.println("RemindersTest: " + checks + " checks passed");
    }
}

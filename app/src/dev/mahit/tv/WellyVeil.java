package dev.mahit.tv;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * What a brain never gets to see: the names of the people on this TV and its network addresses. They go out as {name},
 * {p2} and {ip1}, and come back as themselves in the answer and in what the brain asks a tool for, so "a film for me and
 * Max" still works. Pure Java, for tools/WellyVeilTest.java.
 */
final class WellyVeil {
    private static final Pattern IP = Pattern.compile("(?<![\\d.])(?:\\d{1,3}\\.){3}\\d{1,3}(?![\\d.])");
    private static final Pattern MARK = Pattern.compile("\\{\\s*(name|p\\d+|ip\\d+)\\s*\\}", Pattern.CASE_INSENSITIVE);

    private final Map<String, String> real = new LinkedHashMap<>();   // "{name}" → the name
    private final List<Pattern> names = new ArrayList<>();
    private final List<String> marks = new ArrayList<>();

    /** `me` first, then everyone else with a profile here. */
    WellyVeil(String me, List<String> others) {
        add("{name}", me);
        int n = 2;
        if (others != null) for (String o : others) if (o != null && !o.equals(me)) add("{p" + n++ + "}", o);
    }

    /** Another name hidden as {name} (the profile's own, when they asked to be called something else); {name} still shows as `me`. */
    WellyVeil also(String name) {
        if (name == null || name.trim().length() < 2 || real.containsValue(name.trim())) return this;
        names.add(0, find(name.trim()));
        marks.add(0, "{name}");
        return this;
    }

    /** Names that are also words, months or an app: hidden only as written, with the capital ("open max", "it will rain"). */
    private static final List<String> WORDS = Arrays.asList(("max will mark may april june august hope grace joy rose art bill jack frank dean sky summer autumn dawn faith "
            + "chase hunter grant drew rob sue guy ray angel star rich miles mom dad mum guest kids me tv welly").split(" "));

    /** In any case otherwise: speech, and words kept for matching, come in lower case. */
    private static Pattern find(String name) {
        return Pattern.compile("(?<![\\p{L}\\p{N}{])" + Pattern.quote(name) + "(?![\\p{L}\\p{N}}])",
                WORDS.contains(name.toLowerCase(Locale.ROOT)) ? 0 : Pattern.CASE_INSENSITIVE | Pattern.UNICODE_CASE);
    }

    private void add(String mark, String name) {
        if (name == null || name.trim().length() < 2) return;
        real.put(mark, name.trim());
        names.add(find(name.trim()));
        marks.add(mark);
    }

    synchronized String hide(String text) {
        if (text == null) return "";
        for (int i = 0; i < names.size(); i++) text = names.get(i).matcher(text).replaceAll(Matcher.quoteReplacement(marks.get(i)));
        Matcher m = IP.matcher(text);
        StringBuffer out = new StringBuffer();
        while (m.find()) m.appendReplacement(out, Matcher.quoteReplacement(address(m.group())));
        return m.appendTail(out).toString();
    }

    private String address(String ip) {
        for (Map.Entry<String, String> e : real.entrySet()) if (e.getKey().startsWith("{ip") && e.getValue().equals(ip)) return e.getKey();
        int n = 1;
        while (real.containsKey("{ip" + n + "}")) n++;
        real.put("{ip" + n + "}", ip);
        return "{ip" + n + "}";
    }

    /** The marks back as what they stand for; one the brain made up is left out. */
    synchronized String show(String text) {
        if (text == null) return "";
        Matcher m = MARK.matcher(text);
        StringBuffer out = new StringBuffer();
        boolean gone = false;
        while (m.find()) {
            String r = real.get("{" + m.group(1).toLowerCase(java.util.Locale.ROOT) + "}");
            gone |= r == null;
            m.appendReplacement(out, Matcher.quoteReplacement(r == null ? "" : r));
        }
        String s = m.appendTail(out).toString();
        return gone ? s.replaceAll(" {2,}", " ").replaceAll("\\s+([,.!?])", "$1").trim() : s;
    }
}

package dev.mahit.tv;

/** Plain requests, understood on the TV: what each must do, and what must not be guessed at. */
public final class WellyWordsTest {
    private static int checks;

    private static void same(String words, String want) {
        checks++;
        StringBuilder got = new StringBuilder();
        for (WellyWords.Call c : WellyWords.parse(words)) got.append(got.length() == 0 ? "" : " | ").append(c);
        if (!want.equals(got.toString())) throw new AssertionError("\"" + words + "\" → " + got + ", not " + want);
    }

    private static final String[][] SAID = {
            // playback
            {"pause", "music action=pause"}, {"Pause it.", "music action=pause"}, {"Hey Welly, pause the movie", "music action=pause"},
            {"play", "music action=play"}, {"resume", "music action=play"}, {"stop", "music action=stop"}, {"stop the music", "music action=stop"},
            {"next", "music action=next"}, {"skip this", "music action=next"}, {"next episode", "music action=next"}, {"previous song", "music action=previous"},
            {"skip forward", "music action=forward"}, {"go back 30 seconds", "music action=back seconds=30"}, {"rewind two minutes", "music action=back seconds=120"},
            {"skip ahead 10", "music action=forward seconds=10"},
            // sound and picture
            {"louder", "volume action=up"}, {"turn it up", "volume action=up"}, {"turn up the volume", "volume action=up"}, {"quieter please", "volume action=down"},
            {"turn the volume down", "volume action=down"}, {"mute", "volume action=mute"}, {"unmute the tv", "volume action=unmute"},
            {"set the volume to 30", "volume action=set level=30"}, {"volume 45%", "volume action=set level=45"},
            {"brighter", "brightness action=up"}, {"it's too dark", "brightness action=up"}, {"dim the screen", "brightness action=down"},
            {"brightness to 60 percent", "brightness action=set level=60"},
            // lights
            {"lights off", "lights on=false"}, {"turn on the lights", "lights on=true"}, {"turn off the living room lights", "lights room=living on=false"},
            {"turn the lights off in my room", "lights room=mine on=false"}, {"turn on my room lamp", "lights room=mine fixture=lamp on=true"},
            {"switch off all the lights", "lights room=all on=false"}, {"turn off every light", "lights room=all on=false"}, {"turn off the lights in the whole house", "lights room=all on=false"},
            {"parents room light off", "lights room=parents on=false"}, {"lights out", "lights on=false"}, {"which lights are on?", "know topic=house"}, {"are any lights on", "know topic=house"}, {"are the lights on?", "know topic=house"}, {"is the kitchen light still on?", "know topic=house"}, {"are the lights off in the garage", "know topic=house"}, {"did I leave the lights on?", "know topic=house"},
            {"turn off the kitchen lights", "lights room=kitchen on=false"}, {"kids' room lights on", "lights room=kids' room on=true"},
            {"turn the dining room lights off", "lights room=dining room on=false"}, {"turn on the reading lamp", "lights room=reading fixture=lamp on=true"},
            {"turn off the lights in the garage", "lights room=garage on=false"}, {"turn off the bedroom lights", "lights room=bedroom on=false"},
            {"set the kitchen lights to 40%", "lights room=kitchen on=true brightness=40"}, {"dim the lights to 20 percent", "lights on=true brightness=20"},
            {"turn off the fan", "lights room=fan on=false"}, {"turn off everything in the living room", "lights room=living room fixture=everything on=false"},
            {"turn everything off in the kitchen", "lights room=kitchen fixture=everything on=false"}, {"switch off everything in my room", "lights room=mine fixture=everything on=false"}, {"turn off everything in the house", "lights room=all fixture=everything on=false"},
            {"turn the coffee maker on", "lights room=coffee maker on=true"},
            {"movie mode", "scene name=movie"}, {"dim my room", "scene name=movie"},
            {"make it warmer", "home action=warmer"}, {"turn the AC off", "home action=off"},
            // off
            {"turn off the tv", "screen_off"}, {"turn the TV off", "screen_off"}, {"good night", "screen_off"},
            {"turn off in 30 minutes", "sleep_timer minutes=30"}, {"set a sleep timer for an hour", "sleep_timer minutes=60"},
            {"sleep timer 45 minutes", "sleep_timer minutes=45"}, {"set a 20 minute timer", "sleep_timer minutes=20"},
            {"turn the tv off in half an hour", "sleep_timer minutes=30"}, {"cancel the sleep timer", "sleep_timer minutes=0"},
            {"do not disturb", "do_not_disturb on=true"}, {"turn off do not disturb", "do_not_disturb on=false"},
            // reminders
            {"remind me in 10 minutes to check the oven", "reminder action=set when=in 10 minutes text=check the oven"},
            {"remind me to call mum at 8 pm", "reminder action=set when=at 8 pm text=call mum"},
            {"remind me to feed the cat and the dog tomorrow at 9 am", "reminder action=set when=tomorrow at 9 am text=feed the cat and the dog"},
            {"what are my reminders?", "reminder action=list"}, {"cancel my reminders", "reminder action=cancel text=all"},
            {"cancel the oven reminder", "reminder action=cancel text=oven"}, {"Delete the reminder about the oven", "reminder action=cancel text=oven"},
            {"remind me to call mom on friday at 8 pm", "reminder action=set when=on friday at 8 pm text=call mom"},
            {"remind me at quarter to 10 to take the bread out", "reminder action=set when=at quarter to 10 text=take the bread out"},
            {"remind me on friday at 8 to buy milk", "reminder action=set when=on friday at 8 text=buy milk"},
            {"remind me to stretch", "reminder action=set text=stretch"}, {"remind me later to stretch", "reminder action=set when=later text=stretch"},   // no time: the tool asks for one
            {"remind me to be at the gym in twenty minutes", "reminder action=set when=in twenty minutes text=be at the gym"},
            // asking
            {"What’s the weather?", "weather"}, {"weather", "weather"}, {"what's the weather like in Paris?", "weather place=paris"},
            {"will it rain today?", "know topic=weather"}, {"do I need an umbrella", "know topic=weather"}, {"what time is it?", "know topic=now"},
            {"what day is it", "know topic=now"}, {"what's playing?", "whats_playing"}, {"how long is left?", "know topic=playing"},
            {"when does this end", "know topic=playing"}, {"what's on tonight?", "whats_on"}, {"NBA scores", "scores league=nba"},
            {"what NBA games are on tonight?", "scores league=nba"}, {"are there any football games today", "scores league=nfl"}, {"is there a hockey game on tonight?", "scores league=nhl"}, {"nba games tonight", "scores league=nba"},
            {"what are the football scores", "scores league=nfl"}, {"who is that?", "insight"}, {"who's in Dune", "insight title=dune"},
            {"catch me up", "catch_up"}, {"catch me up on Severance", "catch_up title=severance"}, {"what can you do?", "know topic=help"},
            {"what do you remember about me?", "know topic=about_me"}, {"what did you change?", "know topic=did"}, {"undo that", "undo"}, {"put it back", "undo"},
            // what Welly remembers, before any AI
            {"I hate horror", "remember kind=taste about=horror like=false"}, {"I really love Tom Hanks", "remember kind=taste about=Tom Hanks like=true"},
            {"That's wrong, I like musicals now", "remember kind=taste about=musicals like=true"}, {"I don't like spiders", "remember kind=taste about=spiders like=false"},
            {"call me max power", "remember kind=name about=Max Power"}, {"forget that", "forget"}, {"forget that I like football", "forget what=i like football"},
            {"forget everything", "show_setting key=welly.forget"}, {"stop learning", "learning action=off"}, {"don't learn tonight", "learning action=tonight"},
            {"I love comedies but hate horror", "remember kind=taste about=comedies like=true | remember kind=taste about=horror like=false"},
            {"I don't like horror or war movies", "remember kind=taste about=horror like=false | remember kind=taste about=war movies like=false"},
            {"I hate Saw or Hostel", "remember kind=taste about=Saw like=false | remember kind=taste about=Hostel like=false"},
            {"I love Romeo and Juliet", "remember kind=taste about=Romeo and Juliet like=true"},
            {"Horror never scares me", ""}, {"horror doesn't scare me", ""}, {"horror scares me", "remember kind=taste about=horror like=false"},
            {"I like the first one", ""}, {"I don't like any of those", ""}, {"I hate these", ""}, {"I didn't... I don't like the ending", ""}, {"I love the ending", ""},
            {"I love The Last of Us", "remember kind=taste about=The Last of Us like=true"}, {"I'm sick of Star Wars", ""},
            {"call me later", ""}, {"call me back in ten minutes", ""}, {"call me when it's over", ""}, {"call me an idiot", ""},
            {"start learning again", "learning action=on"}, {"that wasn't me", "learning action=not_me"}, {"I love you", ""}, {"I like it", ""}, {"I love it when it rains", ""}, {"I like to watch something funny tonight", ""},
            // better picks and more knowledge
            {"I've seen it", "seen"}, {"I’ve already seen that one", "seen"}, {"already watched it", "seen"}, {"seen it already", "seen"},
            {"I've seen Dune", "seen title=dune"}, {"I have already watched The Office before", "seen title=the office"},
            {"I've seen enough", ""}, {"I've seen better", ""}, {"I've seen everything on Netflix", ""}, {"I've watched all of these", ""}, {"I've seen worse", ""},
            {"not for me", "rate like=false"}, {"That's not my thing", "rate like=false"}, {"I loved that", "rate like=true"}, {"it was amazing", "rate like=true"},
            {"my team is the lakers", "remember kind=team about=Lakers like=true"}, {"how did my team do?", "scores mine=true"},
            {"when does my team play next", "scores mine=true next=true"}, {"when do the lakers play next", "scores team=lakers next=true"},
            {"when does arsenal play", "scores team=arsenal next=true"}, {"did arsenal win", "scores team=arsenal"}, {"how did the Arsenal do", "scores team=arsenal"}, {"play the trailer", "title_info what=trailer"},
            {"show me the trailer for Dune", "title_info what=trailer title=dune"}, {"when's the next episode?", "title_info what=next_episode"},
            {"when is the next episode of Severance out", "title_info what=next_episode title=severance"},
            {"show me the rest of that series in order", "title_info what=series"}, {"the harry potter movies in order", "title_info what=series title=harry potter"},
            {"what did I watch in October?", "know topic=watched"}, {"what have I been watching lately", "know topic=watched"}, {"what did I watch last week", "know topic=watched"},
            {"what did I watch yesterday", "know topic=watched"},
            {"have I seen Inception", "search_titles query=inception"},
            // routines
            {"when I say movie night turn the lights off and open Netflix", "routine action=save name=movie night steps=turn the lights off and open netflix"},
            {"When I say \"bedtime\", lights off, then set a sleep timer for 30 minutes", "routine action=save name=bedtime steps=lights off, then set a sleep timer for 30 minutes"},
            {"when I say good night", ""}, {"when I say movie night make me a sandwich", ""},
            {"what routines do I have?", "routine action=list"}, {"delete movie night", "routine action=delete name=movie night"},
            {"forget the movie night routine", "routine action=delete name=movie night"},
            {"remove Dune from my list", ""}, {"delete that", ""}, {"delete Netflix", ""}, {"delete the garage routine", "routine action=delete name=garage"},
            {"tell me about the Eiffel Tower", "wikipedia query=the eiffel tower"}, {"who is Tom Hanks", "wikipedia query=tom hanks"},
            {"what is a black hole?", "wikipedia query=black hole"}, {"who is that", "insight"}, {"what is playing", "whats_playing"},
            // something to watch
            {"find a funny film", "search_titles kind=movie genre=comedy"}, {"find me a comedy under two hours", "search_titles kind=movie genre=comedy max_runtime=120"},
            {"find a scary movie under 100 minutes", "search_titles kind=movie genre=horror max_runtime=100"}, {"show me a documentary", "search_titles kind=movie genre=documentary"},
            {"find a family show", "search_titles kind=tv genre=family"}, {"find a science fiction movie", "search_titles kind=movie genre=sci-fi"},
            {"recommend a funny christmas movie", "search_titles kind=movie genre=comedy theme=christmas"}, {"find a christmas movie", "search_titles kind=movie theme=christmas"},
            {"show me a christmas comedy under two hours", "search_titles kind=movie genre=comedy theme=christmas max_runtime=120"},
            {"find a scary halloween movie", "search_titles kind=movie genre=horror theme=halloween"}, {"find a christmas story", "search_titles query=a christmas story"},
            {"find something funny", "search_titles kind=movie genre=comedy"}, {"something scary to watch", "search_titles kind=movie genre=horror"},
            {"I want something really silly", "search_titles kind=movie genre=comedy"}, {"find something borrowed", "search_titles query=something borrowed"},
            {"something to watch", "search_titles kind=movie"}, {"what should I watch?", "search_titles kind=movie"}, {"find something", "search_titles kind=movie"},
            {"pick for me", "search_titles kind=movie cards=1"}, {"just pick one", "search_titles kind=movie cards=1"}, {"you choose", "search_titles kind=movie cards=1"},
            {"ask my Mac how much the red mug is", "mac question=how much the red mug is"}, {"ask my mac to find a mug and put it in the cart, then read me the price", "mac question=find a mug and put it in the cart, then read me the price"},
            {"on my computer, check my orders", "mac question=check my orders"}, {"ask my mac about that", ""},
            {"surprise me", "search_titles kind=movie cards=1"}, {"pick a movie for everyone", "family_pick profiles=everyone"},
            {"find Mission Impossible movies", "search_titles query=mission impossible movies"}, {"search for Tom Hanks", "search_titles query=tom hanks"},
            {"play Moana", "play query=moana"}, {"watch Lilo and Stitch", "play query=lilo and stitch"}, {"find Beauty and the Beast", "search_titles query=beauty and the beast"},
            {"my list", "my_list action=list"}, {"something for the family", "family_pick profiles=everyone"},
            {"find lofi beats on youtube", "youtube query=lofi beats"}, {"search youtube for how to tie a tie", "youtube query=how to tie a tie"},
            // apps and screens
            {"open Netflix", "launch_app name=netflix"}, {"open the Disney+ app", "launch_app name=disney+"}, {"close YouTube", "close_app name=youtube"},
            {"HDMI 1", "input name=hdmi 1"}, {"switch to hdmi 2", "input name=hdmi 2"}, {"open live tv", "input name=live tv"},
            {"go home", "open_screen screen=home"}, {"open settings", "open_screen screen=settings"}, {"show recent apps", "open_screen screen=recents"},
            {"open the control center", "open_screen screen=quick_panel"}, {"start the screensaver", "open_screen screen=screensaver"},
            {"open wifi settings", "settings page=wifi"}, {"dark mode", "change_setting key=appearance.theme value=dark"}, {"lock the tv", "tv_lock"},
            {"play rain sounds", "tv_sounds sound=rain"}, {"turn off the rain", "tv_sounds sound=off"}, {"move this to the bedroom", "move_to_tv tv=bedroom"},
            {"continue here", "continue_here"}, {"carry on from the living room", "continue_here tv=living room"},
            {"continue what I was watching in the bedroom", "continue_here tv=bedroom"}, {"carry on watching here", "continue_here"},
            {"continue watching from the beginning", ""}, {"carry on from the garage", ""},
            {"not now", ""}, {"not right now", ""}, {"don't offer that", "continue_here not_now=true"},
            {"stop offering that show", "continue_here not_now=true"}, {"not now for that show", "continue_here not_now=true"},
            {"carry on from the tv", ""}, {"carry on from the living room tv", "continue_here tv=living room tv"},
            {"carry on from the living room", "continue_here tv=living room"},
            // several
            {"pause and turn the lights on", "music action=pause | lights on=true"},
            {"open Netflix and turn off the lights", "launch_app name=netflix | lights on=false"},
            {"dim my room and find a movie", "scene name=movie | search_titles kind=movie"},   // the Welly tab's button
            {"dim my room, find a comedy under two hours and play it", "scene name=movie | search_titles kind=movie genre=comedy max_runtime=120 | play"},
            {"mute, then turn off in an hour and a half", "volume action=mute | sleep_timer minutes=90"},
            // a taste said in passing
            {"My favourite movie is Dune", "remember kind=title about=Dune like=true"}, {"my favorite actor is Tom Hanks", "remember kind=person about=Tom Hanks like=true"},
            {"The Office is my comfort show", "remember kind=taste about=The Office like=true"}, {"I'm a huge fan of heist movies", "remember kind=taste about=heist movies like=true"},
            {"I'm obsessed with Severance", "remember kind=taste about=Severance like=true"}, {"I'm so tired of horror", "remember kind=taste about=horror like=false"},
            {"I'm tired of waiting", ""}, {"I'm into it", ""},
            // not for here
            {"why is the sky blue?", ""}, {"tell me a joke", ""}, {"", ""}, {"   ", ""}, {"welly", ""},
            {"turn the lights off and tell me a joke", ""}, {"set the volume to loud", ""}, {"set a timer for 500 hours", ""},
    };

    public static void main(String[] a) {
        WellyWords.routines = () -> java.util.Collections.singleton("movie night");
        WellyWords.tvs = () -> java.util.Arrays.asList("Living Room TV", "Bedroom");   // the home's other TVs (TvHome)
        for (String[] s : SAID) same(s[0], s[1]);
        checks++;
        if (!WellyWords.personal(WellyWords.parse("I hate horror")) || WellyWords.personal(WellyWords.parse("lights off"))
                || WellyWords.personal(WellyWords.parse("forget my reminders")) || !WellyWords.personal(WellyWords.parse("not for me")) || !WellyWords.personal(WellyWords.parse("I've seen it")) || WellyWords.personal(WellyWords.parse("I've seen Dune")) || !WellyWords.personal(WellyWords.parse("delete movie night"))
                || !WellyWords.routineName("Start the Movie Night routine!").equals("movie night")) throw new AssertionError("personal: only what they say about themselves");
        checks++;
        if (!WellyWords.chat(WellyWords.parse("I hate horror")) || !WellyWords.chat(WellyWords.parse("I loved that")) || WellyWords.chat(WellyWords.parse("forget that"))
                || WellyWords.chat(WellyWords.parse("not for me"))) throw new AssertionError("chat: what a brain may react to");
        for (String y : new String[] {"yes", "Yes!", "yeah", "ok", "do it", "Yes, do it", "Ja"}) {
            checks++;
            if (!WellyWords.yes(y, "Ja")) throw new AssertionError("a yes: " + y);
        }
        for (String n : new String[] {"no", "yesterday", "yes but later", "okay google", "", "what?", "Nein"}) {
            checks++;
            if (WellyWords.yes(n, "Ja")) throw new AssertionError("not a yes: " + n);
        }
        for (String n : new String[] {"not now", "Not right now.", "no", "Nein"}) {   // "not now" answers "Are you sure?"
            checks++;
            if (!WellyWords.no(n, "Nein")) throw new AssertionError("a no: " + n);
        }
        checks++;
        if (WellyWords.no("not now for that show", "Nein") || WellyWords.knownTv("tv")
                || !WellyWords.knownTv("The Bedroom") || !WellyWords.knownTv("living room")) throw new AssertionError("knownTv: whole words of a TV's name");
        // Why it didn't work, when Welly knows: never only "That didn't work."
        String[][] whys = {{"a Kids profile is on and this isn't for it: say kindly", "kids"},
            {"no TMDB key on this TV, so no title search", "key"},
            {"nothing is playing", "silent"}, {"Now Playing is off in Settings, so I can't see what's playing", "now playing"},
            {"couldn't tell when \"later\" is: a time like in 20 minutes", "time"},
            {"this TV's volume is fixed (a soundbar or receiver controls it)", "volume"},
            {"Do Not Disturb needs WellyTV mode", "mode"}, {"couldn't close Netflix (it needs WellyTV mode)", "mode"},
            {"Wikipedia has nothing on zzz", "nothing"}, {"no reminder matches \"x\"", "nothing"}, {"TMDB doesn't know \"x\"", "nothing"},
            {"Unable to resolve host \"api.tmdb.org\"", "offline"}, {"java.lang.IllegalStateException", ""}};
        for (String[] w : whys) {
            checks++;
            if (!WellySay.cause(w[0]).equals(w[1])) throw new AssertionError(w[0] + " → " + WellySay.cause(w[0]) + ", not " + w[1]);
        }
        // Plain controls are done on the TV at once; what's worth a thought, or could mean something else, goes to the brain.
        for (String s : new String[] {"volume 20", "pause", "open Netflix", "open prime video", "brighter", "turn off the lights and set volume to 10", "what time is it",
                "sleep timer 30 minutes", "turn off the tv", "open settings", "undo that"}) {
            checks++;
            if (!WellyWords.instant(WellyWords.parse(s))) throw new AssertionError("at once: " + s);
        }
        for (String s : new String[] {"find a comedy", "start something funny on Netflix", "who is Tom Hanks", "tell me a joke", "play Shrek", "I love horror",
                "volume 20 and find a comedy", "how did the Lakers do", "what should I watch", ""}) {
            checks++;
            if (WellyWords.instant(WellyWords.parse(s))) throw new AssertionError("for the brain: " + s);
        }
        System.out.println("WellyWordsTest: " + checks + " checks passed");
    }
}

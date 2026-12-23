# Where's the Game Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [x]`) syntax for tracking.

**Goal:** Every score that's playing or to come names its channel, and OK on Welly's score card opens that channel's app.

**Architecture:** One pure class, `GameOn`, turns ESPN's channels into a channel name and an app. `HomeData.parseGames` (TV tab) and
`WellyTools` (cards, spoken answers, the AI's data) both use it. The web app has its own small copy that gives the name only.

**Tech Stack:** Java (Android, minSdk 26, no libraries), ES5 for the web app, plain-JVM tests in `tools/`.

**Spec:** `docs/superpowers/specs/2026-12-22-wheres-the-game-design.md` (approved 2026-12-22)

## Global Constraints

- US only, by the TV's country. No new source, setting, permission or background work.
- No channel announced: no line, never a guess. A finished game: no channel, OK does nothing.
- Radio and the teams' local channels are left out. A Spanish channel only when it's the only one.
- Several channels: the first with an app on this TV, else the first named.
- ESPN and ABC: the ESPN app if it's there, else Disney+.
- Nothing is allocated in `onDraw`; web code is ES5; every new string is in all catalogues.

## Review Focus

- A `geoBroadcasts` entry without `market`, `type` or `media`: skipped or counted as national, never a crash that loses all scores. (Task 1)
- An unknown channel ("Victory+"): named, no app, OK does nothing. (Task 1)
- A competition with neither list: no channel. (Task 1)
- A long channel with its app on a 300-wide card: ends in "…". (Task 2, seen on the TV)
- An app uninstalled after the card was drawn: the note, not a crash. (Task 2, seen on the TV)

---

### Task 1: The channel and its app

**Files:** Create `app/src/dev/mahit/tv/GameOn.java`, `tools/GameOnTest.java`. Modify `tools/check.sh` (beside `WeatherParseTest`).

**Interfaces:** Produces `static GameOn GameOn.of(JSONObject competition, Predicate<String> has)` (null: nothing to say; `has` null:
outside the US), with `String channel`, `String app` (null: none), `String pkg` (null: not on this TV).

- [x] **Step 1: The failing test**, asserting: CBS → Paramount+ `com.cbs.ott`; ABC → Disney+ without the ESPN app, ESPN with it;
  Fox without Fox One → app "Fox One", pkg null; USA Net + Universo → "USA Network", no app; Universo alone → Peacock; radio and
  Home/Away markets → null; TNT + truTV once; a team schedule's `broadcasts`, with and without `market`; an unknown channel;
  broken entries; `has` null → null.
- [x] **Step 2: Run it:** doesn't compile. **Step 3: Write `GameOn`.** **Step 4: Run it:** passes. **Step 5: Commit.**

### Task 2: Welly's cards and answers

**Files:** Modify `WellyTools.java` (`scoreCard`, `scores`, `team`, the tool's description, new `boolean openGame(WellyCards.Card)`),
`WellyCards.java` (`GameOn on`, `fitOn`, `drawScore`), `WellyView.java` (`activate`), `WellySay.java` (`scores` with `next`), `app/assets/i18n/*.json`.

**Interfaces:** Consumes `GameOn.of`. Produces `static Predicate<String> HomeApps.gameApps(Context)`: null outside the US, else "can this package be opened".

- [x] **Step 1:** the card's last line, "On {channel}", then "  ·  " and the app when its name differs; the two teams move up to make room.
- [x] **Step 2:** `scores` and `team` put `channel` and `app` in each game's JSON; `WellySay` ends the next game with the channel.
- [x] **Step 3:** OK: no app, nothing; app missing, "That app isn't on this TV."; else `HomeApps.open` (it asks for a locked app's passcode).
- [x] **Step 4:** "On {channel}" in all 29 catalogues; `python3 tools/translate.py --check`. Commit.

### Task 3: The TV tab's Scores card

**Files:** Modify `HomeData.java` (`Game.channel`, `parseGames(String, Predicate<String>)`), `GlanceView.java`, `tools/WeatherParseTest.java`.

- [x] **Step 1: The failing test:** a coming game on CBS has channel "CBS", a finished one has none, and `parseGames(body, null)` has none.
- [x] **Step 2:** the channel after the time (or the live clock), "8:15 PM  ·  CBS". Run the test. Commit.

### Task 4: LG and Samsung

**Files:** Modify `web/data.js` (`gameChannel(competition, state)`), `web/glance.js`, `web/welly.js`, `web/welly.css`. Create `tools/web-gameon-test.js`; run it in `tools/check.sh` (web).

- [x] **Step 1: The failing test:** the same channel rules as Task 1, names only, "" outside the US. **Step 2:** write it. **Step 3:** run, look at it in the browser, commit.

### Task 5: Notes and all checks

- [x] `CLAUDE.md` (The code), `docs/notes/TODO.md` (11d: built; TV checks; the yearly rights check). `tools/check.sh android` and `web`. One fresh review of the branch. Commit.

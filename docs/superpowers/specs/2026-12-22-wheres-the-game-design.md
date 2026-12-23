# Where's the Game: every score says where it's on

Written and approved 2026-12-22, built the same day. Not on the TV yet. A small change.

## What it's for

The top idea in `docs/notes/TV-COMPLAINTS.md`: 46 % of fans have missed a game because they couldn't find where it was on.
Welly shows scores today, but never the channel.

**It works if** someone asks Welly "NFL games", sees where each one is on, and OK opens that app.
**It has failed if** it names the wrong channel, opens the wrong app, or promises a game the app then refuses without a word of warning here.

## Approaches

1. **Welly's answers first (the owner's pick, 2026-12-22).** Score cards there can already be selected; OK does nothing on them yet.
2. The TV tab's Scores card too. Nothing in that card can be selected, so it needs new arrow-key movement on the main screen. Later, if it's missed.
3. Welly's AI guesses the app. Slower, needs a key, can be wrong. Ruled out.

## What people see

    NFL                  Thu 8:15 PM
    KC
    BUF
    On Prime Video

- **Score card in Welly**: one more line, "On CBS · Paramount+" (the channel, then the app when its name differs). Only for a game
  that's playing or still to come. A finished game stays as it is.
- **OK on it** opens the app, not the game itself. If the app isn't on this TV: "That app isn't on this TV."
  A channel with no app (USA Network, CW): the card names the channel and OK does nothing.
- **Welly's spoken answers**: "When do the Bills play?" ends with the channel. The AI gets the channel and app of each game too.
- **Scores card on the TV tab**: the channel after the time, "8:15 PM · CBS". Text only.
- **LG and Samsung**: the channel's name in the same two places. OK opens nothing.
- **Which games come first** in Welly's answer: those playing, then the nearest to now, past or coming.
- **No channel announced** (common for soccer weeks ahead): no line, never a guess.

## Which app

One table, checked 2026-12-22 for this season:

| Channel | App |
|---|---|
| CBS | Paramount+ |
| NBC, NBCSN, Peacock | Peacock |
| ABC, ESPN, ESPN2, ESPNU, ESPNEWS, SEC and ACC Network, ESPN+ | the ESPN app if it's there, else Disney+ |
| TNT, truTV, TBS | HBO Max |
| Fox, FS1, FS2, Big Ten Network | Fox One |
| Prime Video, Apple TV, Netflix, Disney+, Hulu, Paramount+ | itself |
| USA Network, CW, CBS Sports Network, NBA TV, anything else | none: the name only |

- Radio and the teams' own local channels are left out.
- Several channels: the first with an app on this TV, else the first named. A Spanish channel (Telemundo, Universo) only when
  it's the only one, so an English speaker isn't sent to it by surprise.
- Rights change every summer: the table carries its date, and TODO gets a yearly check.

Counted on 2026-12-22, over nine leagues: 86 of 101 games have an app on the owner's TV (a few fewer once the Spanish rule
applies). NFL 10 of 16: the other 6 are on Fox, and Fox One isn't installed.

## Limits, said plainly

- US channels only. Outside the US the lines stay off, by where the TV is (`Place.region`), not its language.
- Welly sees which apps are installed, not what's paid for. Disney+ needs an ESPN plan, HBO Max its Standard plan or higher.
- A local team's game can be blacked out in its streaming app; ESPN's data doesn't say so.
- Kids mode: OK opens only apps allowed there, as everywhere else.

## How (the builder's calls)

- One small class without Android in it reads the channel and picks the app, used by `HomeData.parseGames`, `WellyTools.scoreCard`
  and `game`. It reads both shapes ESPN sends: `geoBroadcasts` on the scoreboard, `broadcasts` in a team's schedule (soccer's
  has no `market`: counted as national).
- Opening goes through `HomeApps.open`, like Welly's other cards. No new source, setting, permission or background work.
- New words in all of the app's languages; "That app isn't on this TV." exists.
- Tests: both shapes, radio and local left out, several channels, the Spanish rule, no channel, an app missing, a finished game.
- On the TV: a card with each kind of answer, OK on one app, the longest line, a right-to-left language. Put the TV back after.

## Left out

The TV tab's card being selectable, a reminder before a game, asking which services are paid for, scores outside the US.

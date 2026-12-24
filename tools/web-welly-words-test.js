/* web/welly-words.js: the LG and Samsung Welly's plain requests, secrets, veil and brain choice (as Google TV's). */
'use strict';
var fs = require('fs'), vm = require('vm'), path = require('path');
var box = {window: {}};
vm.runInNewContext(fs.readFileSync(path.join(__dirname, '..', 'web', 'welly-words.js'), 'utf8') + '\nwindow.W = WellyWords;', box);
var W = box.window.W, checks = 0;
function ok(v, m) { checks++; if (!v) throw new Error(m); }
function said(text) { var c = W.parse(text); if (!c) return ''; var a = [], k; for (k in c.args) a.push(k + '=' + c.args[k]); return (c.tool + ' ' + a.join(' ')).trim(); }
function is(text, want) { var got = said(text); ok(got === want, JSON.stringify(text) + ' → ' + JSON.stringify(got) + ', not ' + JSON.stringify(want)); }

is('Hey Welly, call me max power please', 'remember kind=name about=Max Power');
is('I hate horror movies', 'remember kind=taste about=horror movies like=-1');
is('I really love Studio Ghibli', 'remember kind=taste about=Studio Ghibli like=1');
is('I love it', '');
is('My team is the Lakers', 'remember kind=team about=Lakers like=1');
is('remember that I take my coffee black', 'remember kind=other about=I take my coffee black');
is('forget that', 'forget');
is('forget horror', 'forget what=horror');
is('forget everything', 'forget all=true');
is('stop learning', 'learning on=false');
is('start learning again', 'learning on=true');
is('what do you remember about me?', 'know topic=about_me');
is('Open Netflix', 'launch_app name=netflix');
is("what's the weather like", 'weather');
is('NBA scores', 'scores league=nba');
is('what NBA games are on tonight?', 'scores league=nba');
is('are there any football games today', 'scores league=nfl');
is('is there a hockey game on tonight?', 'scores league=nhl');
is('nba games tonight', 'scores league=nba');
is('live sports scores', 'scores league=nfl');
is("what's on tonight", 'whats_on');
is('turn the lights off in the living room', 'lights on=false room=living room');
is('turn off everything in the living room', 'lights on=false room=living room fixture=everything');
is('turn everything off in the kitchen', 'lights on=false room=kitchen fixture=everything');
is('turn on all the lights', 'lights on=true room=all');
is('lights on', 'lights on=true room=');
is('are the lights on?', '');
is('is the kitchen light on', '');
is('which lights are on', '');
is('turn off the kitchen lights', 'lights on=false room=kitchen');
is("kids' room lights on", "lights on=true room=kids' room");
is('turn the lights off in my room', 'lights on=false room=mine');
is('turn on the reading lamp', 'lights on=true room=reading fixture=lamp');
is('switch off the lights in the garage', 'lights on=false room=garage');
is('turn the fan off and play Dune', '');
is('turn off the fan', 'lights on=false room=fan');
is('pick up where I left off', 'continue_watching');
is('tell me a joke', '');
is('My favourite movie is Dune', 'remember kind=taste about=Dune like=1');
is("I'm obsessed with Severance", 'remember kind=taste about=Severance like=1');
is("I'm so sick of superhero origin stories", '');
is("I'm tired of horror", 'remember kind=taste about=horror like=-1');
is("I'm into it", '');
is('horror never scares me', '');
is('I like the first one', '');
is("I don't like any of those", '');
is('call me later', '');
is("I'm sick of Star Wars", '');
is('turn off every light', 'lights on=false room=all');
var two = W.parse('I love comedies but hate horror');
ok(two.args.about === 'comedies' && two.more.length === 1 && two.more[0].args.about === 'horror' && two.more[0].args.like === -1, 'two tastes: ' + JSON.stringify(two));
ok(!W.parse('I love Romeo and Juliet').more && W.parse("I don't like horror or war movies").more.length === 1, 'one title with "and", two genres');
ok(W.secret('the garage code is 4821') && W.tells('my wifi password is hunter2') && !W.tells('how do I change my Netflix password'), 'a secret given away, or only asked about');
var kept = [];
W.tell(kept, 'taste', 'football', 1, 1); W.tell(kept, 'taste', 'It Follows', 1, 2); W.tell(kept, 'other', 'has an italian grandmother', 0, 3);
ok(W.forget(kept, 'I like football').length === 1 && kept.length === 2, 'forget that I like football: ' + JSON.stringify(kept));
ok(W.forget(kept, 'it').length === 1 && kept.length === 1, 'whole words only: ' + JSON.stringify(kept));
ok(W.forget([{kind: 'name', text: 'Captain', like: 0}], 'my name').length === 1, 'forget my name');
ok(W.forget(kept, 'that I').length === 0, 'small words alone forget nothing');
ok(new W.Veil('Priya', ['Priya', 'Max']).hide('a film for priya, open max') === 'a film for {name}, open max', 'lower-case names');
ok(W.chat(W.parse('I love Dune')) && !W.chat(W.parse('forget that')), 'what a brain may react to');
ok(W.personal(W.parse('call me Max')) && !W.personal(W.parse('open netflix')), 'personal');
ok(W.googleTvOnly('pause') && W.googleTvOnly('turn the volume up') && W.googleTvOnly('When I say movie night, lights off') &&
  W.googleTvOnly('find me a heist movie') && !W.googleTvOnly('tell me a joke'), 'Google TV only');

ok(W.secret('my password is hunter2') && W.secret('call 555 123 4567') && W.secret('me@example.com') && W.secret('I live at 12 Oak Street'), 'secrets');
ok(!W.secret('I like 1917') && !W.secret('call me Max'), 'not secrets');

var list = [];
ok(W.tell(list, 'name', 'Max', 0, 1) === '' && W.tell(list, 'name', 'Maxi', 0, 2) === '' && list.length === 1 && W.name(list) === 'Maxi', 'one name');
ok(W.tell(list, 'taste', 'horror', -1, 3) === '' && W.line(list[1]) === "Doesn't like horror", 'a dislike');
ok(W.tell(list, 'other', 'my pin is 1234', 0, 4) === 'secret' && list.length === 2, 'no secrets kept');
ok(W.forget(list, 'horror').length === 1 && list.length === 1 && W.forget(list).length === 1 && list.length === 0, 'forget');
ok(W.notice(list, [], 'genre', 'heist films', 1, 5) && W.line(list[0]) === 'Seems to like heist films', 'picked up');
ok(!W.notice(list, [W.mark('cats')], 'title', 'Cats', 1, 6) && !W.notice(list, [], 'other', 'has a doctor appointment', 0, 6) &&
  W.notice(list, [], 'title', 'Doctor Who', 1, 6), 'not what they took back, nor their health');
ok(W.tell(list, 'taste', 'heist films', -1, 7) === '' && !W.notice(list, [], 'genre', 'heist films', 1, 8) && list.length === 2, 'what they say wins');
list.length = 0;
for (var i = 0; i < W.TOLD; i++) W.tell(list, 'other', 'fact ' + i, 0, i);
ok(W.tell(list, 'other', 'one more', 0, 999) === 'full', '200 at most');

var v = new W.Veil('Robin', ['Robin', 'Alex'], 'Max');
var hidden = v.hide('Robin and Alex, also Max, at 192.168.1.20; Maxwell stays');
ok(hidden === '{name} and {p2}, also {name}, at {ip1}; Maxwell stays', 'hide: ' + hidden);
ok(v.show('Hi {name}, {p2} too, {p9} gone. {ip1}') === 'Hi Robin, Alex too, gone. 192.168.1.20', 'show: ' + v.show('Hi {name}, {p2} too, {p9} gone. {ip1}'));

ok(W.where('', 'manager', false, true) === 'online' && W.where('', 'guest', true, true) === 'mac' && W.where('online', 'guest', false, true) === 'tv', 'Guest never online');
ok(W.where('tv', 'manager', true, true) === 'tv' && W.where('mac', 'standard', false, true) === 'tv' && W.where('', 'standard', false, false) === 'tv', 'where');
ok(W.instant(W.parse('open Netflix')) && W.instant(W.parse('lights off')) && !W.instant(W.parse('weather')) && !W.instant(W.parse('open something funny on Netflix')) && !W.instant(null), 'plain controls at once');
console.log('web-welly-words-test: ' + checks + ' checks passed');

/* web/data.js's gameChannel: the channel a game is on, by the rules of GameOnTest (names only: LG and Samsung open no app). */
'use strict';
var fs = require('fs'), vm = require('vm'), path = require('path');
var src = fs.readFileSync(path.join(__dirname, '..', 'web', 'data.js'), 'utf8');
var at = src.indexOf('function gameChannel('), checks = 0;
if (at < 0) throw new Error('web/data.js has no gameChannel');
function load(us) {
  var box = {Place: {country: us ? 'US' : 'CA', fahrenheit: true}};
  vm.runInNewContext(src.slice(at, src.indexOf('\n}\n', at) + 3) + 'this.f = gameChannel;', box);
  return box.f;
}
var f = load(true);
function is(got, want, why) { checks++; if (got !== want) throw new Error(why + ': wanted "' + want + '", got "' + got + '"'); }
function c(type, market, name) { return {type: {shortName: type}, market: market ? {type: market} : undefined, media: {shortName: name}}; }
function tv(name) { return c('TV', 'National', name); }
function geo() { return {geoBroadcasts: Array.prototype.slice.call(arguments)}; }

is(f(geo(tv('CBS')), 'pre'), 'CBS', 'a channel');
is(f(geo(tv('CBS')), 'in'), 'CBS', 'while playing');
is(f(geo(tv('CBS')), 'post'), '', 'a finished game');
is(f(geo(tv('TNT'), tv('truTV')), 'pre'), 'TNT', 'the first named');
is(f(geo(c('STREAMING', 'National', 'Universo'), tv('USA Net')), 'pre'), 'USA Network', 'Spanish only when alone');
is(f(geo(tv('Universo')), 'pre'), 'Universo', 'Spanish alone');
is(f(geo(c('Radio', 'National', 'ERADM'), c('TV', 'Home', 'MNMT')), 'pre'), '', 'radio and local channels');
is(f({broadcasts: [c('TV', null, 'NBC')]}, 'pre'), 'NBC', 'without a market');
is(f({broadcasts: [{market: 'national', names: ['NBC']}]}, 'pre'), '', 'the short list');
is(f(geo({}, null, {media: {}}, tv('Victory+')), 'pre'), 'Victory+', 'broken entries');
is(f(geo(tv('NFL Net')), 'pre') + ', ' + f(geo(tv('NHL Net')), 'pre') + ', ' + f(geo(tv('MLB Net')), 'pre') + ', ' + f(geo(tv('ESPN Unlmtd')), 'pre'),
  'NFL Network, NHL Network, MLB Network, ESPN Unlimited', 'short names');
is(f({}, 'pre') + f(geo(), 'pre') + f(null, 'pre'), '', 'nothing announced');
is(load(false)(geo(tv('CBS')), 'pre'), '', 'outside the US');

// When a game starts, in the TV's own time.
process.env.TZ = 'America/New_York';
var gt = src.indexOf('function gameTime('), tb = {formatDate: function (k) { return k === 'format|EEE' ? 'Fri' : k === 'format|h:mm a' ? '8:15 PM' : '?'; }, I18N: {locale: function () { return 'en-US'; }}, Date: Date};
if (gt < 0) throw new Error('web/data.js has no gameTime');
vm.runInNewContext(src.slice(gt, src.indexOf('\n}\n', gt) + 3) + 'this.f = gameTime;', tb);
function sched(name, valid) { return {date: '2026-12-26T01:15Z', status: {type: {name: name, shortDetail: 'ESPN'}}, competitions: [{timeValid: valid}]}; }
is(tb.f(sched('STATUS_SCHEDULED', true), Date.parse('2026-12-25T06:00Z')), '8:15 PM', 'tonight');
is(tb.f(sched('STATUS_SCHEDULED', true), Date.parse('2026-12-25T04:59Z')), 'Fri 8:15 PM', 'tomorrow');
is(tb.f(sched('STATUS_SCHEDULED', true), Date.parse('2026-12-01T04:59Z')), 'Dec 25 8:15 PM', 'weeks away');
is(tb.f(sched('STATUS_SCHEDULED', false), 0) + tb.f(sched('STATUS_DELAYED', true), 0) + tb.f({}, 0), '', 'not known: ESPN says it');

// Welly's cards: playing first, then the nearest to now, as WellyTools.nearestFirst.
var w = fs.readFileSync(path.join(__dirname, '..', 'web', 'welly.js'), 'utf8'), from = w.indexOf('  function nearestFirst(');
if (from < 0) throw new Error('web/welly.js has no nearestFirst');
var box = {};
vm.runInNewContext(w.slice(from, w.indexOf('\n  }\n', from) + 5) + 'this.f = nearestFirst;', box);
function g(date, state) { return {date: date, status: {type: {state: state}}}; }
is(box.f([g('2026-12-24T18:00Z', 'post'), g('2026-12-27T14:00Z', 'post'), g('2026-12-27T18:00Z', 'in'), g('2026-12-27T21:00Z', 'pre'), g('2026-12-29T01:15Z', 'pre')],
  Date.parse('2026-12-27T19:00Z')).map(function (e) { return e.date.slice(8, 13); }).join(' '), '27T18 27T21 27T14 29T01 24T18', 'the order');
// The whole answer: each card keeps its own teams and channel after the sorting.
function game(date, state, home, away, channel) {
  return {date: date, status: {type: {state: state, shortDetail: state}}, competitions: [{geoBroadcasts: [tv(channel)],
    competitors: [{homeAway: 'home', team: {abbreviation: home}, score: '0'}, {homeAway: 'away', team: {abbreviation: away}, score: '0'}]}]};
}
var soon = new Date(Date.now() + 3600000).toISOString(), old = new Date(Date.now() - 9e8).toISOString(), cards = [];
var all = {gameTime: function () { return ''; }, LEAGUES: {nfl: 'football/nfl'}, gameChannel: f, get: function (url, done) { done({events: [game(old, 'post', 'NYG', 'DAL', 'Fox'), game(soon, 'pre', 'BUF', 'KC', 'CBS')]}); }};
vm.runInNewContext(w.slice(from, w.indexOf('\n  }\n', w.indexOf('  function scores(league', from)) + 5) + 'this.f = scores;', all);
all.f('nfl', cards, function () {});
is(cards.map(function (c) { return c.away + '@' + c.home + ' ' + c.channel; }).join(', '), 'KC@BUF CBS, DAL@NYG ', 'the cards');
console.log('web-gameon-test: ' + checks + ' checks passed');

/* web/data.js's gameChannel: the channel a game is on, by the rules of GameOnTest (names only: LG and Samsung open no app). */
'use strict';
var fs = require('fs'), vm = require('vm'), path = require('path');
var src = fs.readFileSync(path.join(__dirname, '..', 'web', 'data.js'), 'utf8');
var at = src.indexOf('function gameChannel('), checks = 0;
if (at < 0) throw new Error('web/data.js has no gameChannel');
function load(us) {
  var box = {Place: {fahrenheit: us}};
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
is(f({}, 'pre') + f(geo(), 'pre') + f(null, 'pre'), '', 'nothing announced');
is(load(false)(geo(tv('CBS')), 'pre'), '', 'outside the US');
console.log('web-gameon-test: ' + checks + ' checks passed');

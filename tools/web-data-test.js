// Odd answers from TMDB, Open-Meteo and ESPN never stop web/data.js: it says nothing new and asks again later.
var fs=require('fs'),vm=require('vm'),path=require('path'),W=path.join(__dirname,'..','web')+'/';
function ok(v,m){if(!v)throw new Error(m);}
function run(name,bad){
 var ls={},calls=0,errs=[],q=[],now=Date.now();
 var c={console:console,localStorage:{getItem:function(k){return ls[k]===undefined?null:ls[k];},setItem:function(k,v){ls[k]=v;}},location:{search:'',hostname:''},navigator:{userAgent:''},
  CONFIG:{tmdbKey:'0123456789abcdef0123456789abcdef',region:'US',tmdbRegion:'US',latitude:40,longitude:-74,city:'X',currency:'USD',prices:[]},
  Wallpaper:{normalize:function(x){return x;}},setTimeout:function(f,ms){return 1;},clearTimeout:function(){},setInterval:function(){},addEventListener:function(){},
  document:{createElement:function(){return {style:{}};},addEventListener:function(){},documentElement:{className:''},body:{className:''}},TV:{name:'webos',zone:function(){return 'America/New_York';},keys:{}},
  I18N:{lang:'en',base:'en',locale:function(){return 'en-US';},dateNames:{}},tr:function(s){return s;},trf:function(s){return s;},plural:function(s){return s;},formatDate:function(){return '';}};
 c.XMLHttpRequest=function(){var x=this;x.open=function(m,u){x.u=u;};x.setRequestHeader=function(){};x.send=function(){q.push(x);};};
 c.window=c;vm.createContext(c);
 vm.runInContext(fs.readFileSync(W+'data.js','utf8'),c,{filename:'data.js'});
 vm.runInContext('this.D=Data',c);
 function pump(){var n=0;while(q.length&&n++<500){var x=q.shift();if(x.u.indexOf('tmdb')<0)continue;calls++;
   var body=x.u.indexOf('/watch/providers')>0?{results:[{provider_id:8,provider_name:'Netflix'}]}:bad;
   x.readyState=4;x.status=200;x.responseText=JSON.stringify(body);try{x.onreadystatechange();}catch(e){errs.push(e.message);}}}
 c.D.setApps([{id:'netflix',title:'Netflix'}]);
 c.D.refresh();pump();var first=calls;
 // 7 hours later, TMDB healthy again
 bad={results:[]};var real=c.Date;vm.runInContext('(function(){var n=Date.now;Date.now=function(){return n()+7*3600000;};})()',c);
 c.D.refresh();pump();
 ok(!errs.length,name+': '+errs.join('; '));
 ok(calls>first,name+': the picks are never asked for again');
}
run('an empty list',{results:[]});
run('{}',{});
run('null',null);
var src=fs.readFileSync(W+'data.js','utf8');
function boot(ls,answer,host){
 var errs=[],q=[];
 var c={console:console,localStorage:{getItem:function(k){return ls[k]===undefined?null:ls[k];},setItem:function(k,v){ls[k]=v;}},location:{search:'',hostname:''},navigator:{userAgent:''},
  CONFIG:{tmdbKey:'',latitude:40,longitude:-74,city:'X',currency:'USD'},Wallpaper:{normalize:function(x){return x;}},setTimeout:function(){return 1;},clearTimeout:function(){},setInterval:function(){},addEventListener:function(){},
  document:{createElement:function(){return {style:{}};},addEventListener:function(){},documentElement:{className:''},body:{className:''}},TV:{name:'webos',zone:function(){return 'America/New_York';},keys:{}},
  I18N:{lang:'en',base:'en',locale:function(){return 'en-US';},dateNames:{}},tr:function(s){return s;},trf:function(s){return s;},plural:function(s){return s;},formatDate:function(){return '';}};
 c.XMLHttpRequest=function(){var x=this;x.open=function(m,u){x.u=u;};x.setRequestHeader=function(){};x.send=function(){q.push(x);};};
 c.window=c;vm.createContext(c);
 try{vm.runInContext(src,c,{filename:'data.js'});}catch(e){return 'data.js DIES at load: '+e.message;}
 vm.runInContext('this.D=Data',c);c.D.refresh();
 q.forEach(function(x){if(x.u.indexOf((host||'/forecast'))<0)return;x.readyState=4;x.status=200;x.responseText=JSON.stringify(answer);try{x.onreadystatechange();}catch(e){errs.push(e.message);}});
 return errs.join()||c.D;
}
var ls={},d=boot(ls,{current:{temperature_2m:5,weather_code:0}});
ok(typeof d!=='string','a forecast without its days: '+d);
ok(!ls['fmtv.weather'],'and it is not kept: '+ls['fmtv.weather']);
ls={'fmtv.weather':JSON.stringify({place:'40,-74',body:{current:{temperature_2m:5}},at:Date.now()})};
ok(typeof boot(ls,{})!=='string','one kept by an older version: '+boot(ls,{}));
ls={'fmtv.glanceScores':'"nfl"'};
d=boot(ls,{events:[null,{},{competitions:[{competitors:[{homeAway:'home',team:{abbreviation:'NYJ'}},{homeAway:'away',team:{abbreviation:'BUF'}}]}]}]},'espn');
ok(typeof d!=='string','an empty game in the list: '+d);
// The Shabbat card on a Saturday: the forecast starts that day, without the Friday that began it (Glance.shabbat).
var g={document:{},tr:function(s){return s;}};g.window=g;vm.createContext(g);
vm.runInContext(fs.readFileSync(W+'glance.js','utf8')+';this.G=Glance',g,{filename:'glance.js'});
var DAY=86400000,week=[6,0,1,2,3,4,5,6].map(function(d,i){return {weekday:d,rise:i*DAY+3e7,set:i*DAY+6e7};});
var sh=g.G.shabbat(week,week[0].set);
ok(sh&&sh[0]<=week[0].set&&sh[1]===week[0].set+42*60000,'Saturday is Shabbat until tonight');
sh=g.G.shabbat(week,week[0].set+42*60000);
ok(sh&&sh[0]===week[6].set-18*60000,'then the next Friday');
ok(g.G.shabbat(week.slice(1,4),0)===null,'no Friday in the forecast: nothing');
console.log('web-data-test: passed');

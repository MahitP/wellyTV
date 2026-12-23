// An answer that comes back after a profile switch belongs to nobody. The real converse/runTools/saveHistory/loadHistory/profileChanged text of web/welly.js, with stub stores.
var fs=require('fs'),path=require('path'),W=path.join(__dirname,'..','web')+'/';
var src=fs.readFileSync(W+'welly.js','utf8');
function fn(n){var a=src.indexOf('\n  function '+n+'(')+1,b=src.indexOf('\n  }\n',a);return src.slice(a,b+4);}
eval(fs.readFileSync(W+'welly-words.js','utf8').replace('var WellyWords','global.WellyWords'));
var answered=false,stores={ann:{},ben:{}},cur='ann',pending=null;
global.window=global;
global.Profiles={all:function(){return [{name:'Ann'},{name:'Ben'}];},current:function(){return {id:cur,name:cur,role:'standard'};},store:function(){var s=stores[cur];return {get:function(k,d){return s[k]===undefined?d:s[k];},set:function(k,v){s[k]=v;}};}};
var history=[],turnNo=0,skipUntil={},STICKY=1,TOOLS=[],NOTICE={},opts={name:function(){return '';}};
function profile(){return Profiles.current();}function store(){return Profiles.store();}
function system(){return 's';}function brains(){return [{id:'g',model:'m'}];}function learning(){return true;}function status(){}
function told(){return store().get('wellyTold',[]);}function setting(k,d){return store().get(k,d);}function saveTold(l){store().set('wellyTold',l);}
global.tr=function(s){return s;};
function post(b,body,done){pending=done;}
eval(['loadHistory','saveHistory','converse','runTools'].map(fn).join('\n').replace(/finish\(call, r\)/g,'finish(call, r)'));
converse('what is a good anniversary gift for Ben',function(){answered=true;});
cur='ben';turnNo++;history=loadHistory();   // profileChanged()
pending(200,{choices:[{message:{content:'A watch. He will never guess.',tool_calls:[{id:'1','function':{name:'notice',arguments:'{"about":"romantic comedies","kind":"genre","like":true}'}}]}}]});
function ok(v,m){if(!v)throw new Error(m);}
ok(!stores.ben.wellyHistory&&!stores.ben.wellyTold,'kept for Ben: '+JSON.stringify(stores.ben));
ok(!answered,'Ann\'s answer showed on Ben\'s screen');
ok(/profileChanged: function \(\) \{\s+turnNo\+\+;/.test(src),'a profile switch ends the turn');
// A click on a Dock tile with Control Center open, or while an app is being moved: the real hover() of web/home.js.
var home=fs.readFileSync(W+'home.js','utf8'),a=home.indexOf('\n  function hover(node, zone, index)');
var Z={},keyAt=0,mouseAt=1,mm=null,naming=null,saverOn=false,st={shelf:0,drawer:0},did=[];
'TABS TOP HERO SHELF APPS DRAWER SETTINGS EDIT LANG CITY KEY ABOUT RECENTS WELLY HOUSE FOLDER WALLPAPER'.split(' ').forEach(function(n,i){Z[n]=i;});
function sheetOpen(){return false;}function updateFocus(){}function closeDrawer(){did.push('close');st.zone=Z.SHELF;}
function activate(){did.push(st.zone===Z.DRAWER?'drawer '+st.drawer:'shelf '+st.shelf);}
eval(home.slice(a,home.indexOf('\n  }\n',a)+4));
var tile={},toggle={};hover(tile,Z.SHELF,3);hover(toggle,Z.DRAWER,2);
st.zone=Z.DRAWER;tile.onclick();ok(did.join()==='close','outside Control Center closes it: '+did);
did=[];st.zone=Z.DRAWER;toggle.onclick();ok(did.join()==='drawer 2','a card in it still works: '+did);
did=[];st.zone=Z.SHELF;mm={};tile.onclick();ok(!did.length,'nothing opens while an app is being moved: '+did);
did=[];mm=null;tile.onclick();ok(did.join()==='shelf 3','a tile opens: '+did);
console.log('web-welly-test: passed');

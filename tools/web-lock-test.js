// The lock on LG and Samsung: a right passcode always lets the right person in. Runs the real web/lock.js (and motion.js, profiles.js) with a stub page and a manual clock.
var fs=require('fs'),vm=require('vm'),path=require('path'),W=path.join(__dirname,'..','web')+'/';
function node(){var n={className:'',style:{},children:[],childNodes:[],textContent:'',appendChild:function(c){n.children.push(c);n.childNodes.push(c);c.parentNode=n;n.lastChild=c;n.firstChild=n.firstChild||c;return c;},removeChild:function(){},setAttribute:function(){},insertBefore:function(c){return n.appendChild(c);},addEventListener:function(){},getContext:function(){return null;},querySelector:function(){return null;},querySelectorAll:function(){return [];},getBoundingClientRect:function(){return {left:0,top:0,right:10,bottom:10,width:10,height:10};}};
 Object.defineProperty(n,'innerHTML',{set:function(){n.children=[];n.childNodes=[];n.firstChild=n.lastChild=undefined;},get:function(){return '';}});return n;}
function run(keysAfter){
 var now=1e6,q=[],id=0,errors=[],unlocked=[];
 function st(f,ms){q.push({t:now+(ms||0),f:f,id:++id});return id;}
 function clr(i){q=q.filter(function(x){return x.id!==i;});}
 function adv(ms){var end=now+ms;for(;;){q.sort(function(a,b){return a.t-b.t||a.id-b.id;});if(!q.length||q[0].t>end)break;var x=q.shift();now=x.t;try{x.f();}catch(e){errors.push(e.message);}}now=end;}
 var people=[{id:'a',name:'A',role:'standard'},{id:'b',name:'B',role:'standard'}];
 var c={console:console,Math:Math,document:{createElement:node,getElementById:function(){return node();},querySelector:function(){return null;},body:node(),documentElement:node(),addEventListener:function(){}},
  setTimeout:st,clearTimeout:clr,setInterval:function(){return 0;},clearInterval:function(){},requestAnimationFrame:function(){return 1;},addEventListener:function(){},
  TV:{keys:{left:37,up:38,right:39,down:40,ok:13,back:461}},tr:function(s){return s.replace(/^[^|]*\|/,'');},trf:function(s){return s;},I18N:{lang:'en'}};
 c.Saver={wall:function(){},show:function(){},shownWall:function(){}};c.Sound=new Proxy({},{get:function(){return function(){};}});c.Welly=undefined;c.window=c;vm.createContext(c);
 vm.runInContext(fs.readFileSync(W+'motion.js','utf8'),c);
 // Profiles: only what lock.js calls; checkPin is the profile's own code.
 c.Profiles={list:function(){return people;},all:function(){return people;},people:function(){return people;},current:function(){return people[0];},index:function(){return 0;},
  needsPin:function(){return true;},remotePin:function(){return true;},pinLength:function(){return 6;},waitLeft:function(){return 0;},
  checkPin:function(p,d){return d===(p.id==='a'?'UUUUUU':'DDDDDD');},unlock:function(p){unlocked.push(p.id);},avatarUrl:function(){return '';},fitAvatar:function(){},byId:function(i){return people.filter(function(p){return p.id===i;})[0];}};
 vm.runInContext(fs.readFileSync(W+'lock.js','utf8'),c);
 c.Lock.init(node(),{onUnlock:function(){}});
 c.Lock.show({from:'lock'});adv(2000);
 function key(k){try{return c.Lock.key({keyCode:k});}catch(e){errors.push('key: '+e.message);}}
 key(13);adv(500);for(var i=0;i<6;i++){key(38);adv(60);}
 adv(100);                      // the 140 ms check has run: right(), 300 ms to go
 keysAfter.forEach(function(k){key(k);adv(60);});
 adv(5000);
 return {unlocked:unlocked,errors:errors,showing:c.Lock.showing(),okStillSwallowed:key(13),backSwallowed:key(461)};
}
function ok(v,m){if(!v)throw new Error(m);}
[[],[461],[461,39,13],[461,13]].forEach(function(keys){
 var r=run(keys);
 ok(!r.errors.length,'keys '+keys+' in the 0.3 s after a right passcode: '+r.errors);
 ok(r.unlocked.join()==='a','keys '+keys+': let in '+(r.unlocked.join()||'nobody')+', not who typed it');
});
// Guest: where the apps are stays when the TV locks and in a new page; the theme and everything else are forgotten.
(function(){
 var disk={},c={console:console,Math:Math,JSON:JSON,Date:Date,CONFIG:{profiles:[]},tr:function(s){return s;},document:{createElement:node},
  localStorage:{getItem:function(k){return k in disk?disk[k]:null;},setItem:function(k,v){disk[k]=String(v);},removeItem:function(k){delete disk[k];}}};
 c.window=c;
 function page(){vm.createContext(c);vm.runInContext(fs.readFileSync(W+'profiles.js','utf8')+';this.P=Profiles',c);var g=c.P.byId('guest');c.P.unlock(g);return c.P;}
 var P=page(),dock=['netflix','live'];
 P.store().set('shelf',dock);P.store().set('shelfConfig','x');P.store().set('layout',{grid:['a']});P.store().set('theme','dark');P.store().set('chat',['hi']);
 function same(when){var s=P.store();
  ok(JSON.stringify(s.get('shelf',null))===JSON.stringify(dock)&&s.get('shelfConfig','')==='x'&&JSON.stringify(s.get('layout',null))==='{"grid":["a"]}','Guest’s apps moved back '+when);
  ok(s.get('theme','auto')==='auto'&&s.get('chat',null)===null,'Guest’s theme or chat was kept '+when);}
 ok(!/dark|hi"/.test(JSON.stringify(disk)),'Guest’s theme or chat was written down');
 P.lock();P.unlock(P.byId('guest'));same('after a lock');
 P=page();same('in a new page');
 P.resetAll();P.unlock(P.byId('guest'));ok(P.store().get('shelf',null)===null,'a reset leaves Guest’s Dock');
})();
console.log('web-lock-test: passed');

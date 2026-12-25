/* ===== shared by both games. Each game's own file follows, then boot.js ===== */
const $=i=>document.getElementById(i);

/* ---------- saving: Android bridge in the app, localStorage in a browser ---------- */
const KEY='green-table-@@ID@@';
const readSave=()=>{try{const s=window.Native?Native.load():localStorage.getItem(KEY);return JSON.parse(s)||{}}catch(e){return{}}};
const loadSave=own=>Object.assign({look:'green',sound:true,dim:true,lastDaily:'',streak:0,seen:false,games:{}},own,readSave());
const save=()=>{const s=JSON.stringify(S);try{window.Native?Native.save(s):localStorage.setItem(KEY,s)}catch(e){}};

/* ---------- chance and dates ---------- */
// Lehmer generator: products stay below 2^53, so it never relies on integer overflow
const rng=s=>{s=s%2147483646+1;const f=()=>(s=s*48271%2147483647)/2147483647;f();f();f();return f};
const mixUp=(a,r)=>{for(let i=a.length-1;i>0;i--){const j=r()*(i+1)|0;[a[i],a[j]]=[a[j],a[i]]}return a};
const dayKey=(back=0)=>{const d=new Date();d.setDate(d.getDate()-back);return d.getFullYear()+'-'+String(d.getMonth()+1).padStart(2,'0')+'-'+String(d.getDate()).padStart(2,'0')};
const streakNow=()=>S.lastDaily===dayKey()||S.lastDaily===dayKey(1)?S.streak:0;
const dailyWon=key=>{if(S.lastDaily!==key){S.streak=S.lastDaily===dayKey(1)?S.streak+1:1;S.lastDaily=key}};
const comeBack=thing=>(S.streak>1?S.streak+' days in a row. ':'')+'A new '+thing+' arrives tomorrow.';

/* ---------- drawing ---------- */
const INK='#10231d',HINT='#ff7a1a';
const cv=$('c'),cx=cv.getContext('2d');
let G=null,dpr=1,raf=0,busy=false,sprites={};
const kick=()=>{if(!raf)raf=requestAnimationFrame(draw)};
const dpr0=()=>Math.min(3,window.devicePixelRatio||1);
const rr=(g,x,y,w,h,r)=>{g.beginPath();g.moveTo(x+r,y);g.arcTo(x+w,y,x+w,y+h,r);g.arcTo(x+w,y+h,x,y+h,r);g.arcTo(x,y+h,x,y,r);g.arcTo(x,y,x+w,y,r);g.closePath()};
const ring=(x,y,w,h,r,c,lw)=>{rr(cx,x,y,w,h,r);cx.strokeStyle=INK;cx.lineWidth=lw*1.6;cx.stroke();cx.strokeStyle=c;cx.lineWidth=lw;cx.stroke()};
const pulse=(t,t0)=>t-t0<2600?.55+.45*Math.cos((t-t0)/150):1;
const openCanvas=c=>{const r=dpr0(),w=c.clientWidth*r,h=c.clientHeight*r;if(!w||!h)return null;c.width=w;c.height=h;return{g:c.getContext('2d'),w,h,r}};
// Home screen heap, higher at the edges. The lowest row runs off the bottom of the screen on purpose,
// and short screens keep the middle clear for the buttons. foot = the lowest row's centre above the bottom, in widths
const heap=(perWide,perTall,foot,cuts)=>{const o=openCanvas($('pile'));if(!o)return null;
 const wide=o.w>o.h,tw=o.w/(wide?perWide:perTall),low=o.h<=480*o.r;
 o.tw=tw;o.floor=o.h-foot*tw;o.cols=Math.ceil(o.w/tw)+1;
 o.high=i=>{const u=Math.abs((i+.5)*tw/o.w-.5)*2;return wide?(u>cuts[0]?4:u>cuts[1]?3:u>cuts[2]?2:low?0:1):(u>cuts[3]?3:2)};
 return o};

/* ---------- sound, synthesised so nothing is downloaded ---------- */
let ac;
const note=(f,when=0,len=.25,vol=.18,type='sine')=>{if(!S.sound)return;try{ac=ac||new(window.AudioContext||window.webkitAudioContext)();if(ac.state=='suspended')ac.resume();
 const o=ac.createOscillator(),g=ac.createGain(),t=ac.currentTime+when;o.type=type;o.frequency.value=f;g.gain.setValueAtTime(0,t);g.gain.linearRampToValueAtTime(vol,t+.008);g.gain.exponentialRampToValueAtTime(.0005,t+len);o.connect(g).connect(ac.destination);o.start(t);o.stop(t+len+.02)}catch(e){}};
const SND={pick:()=>note(620,0,.09,.12,'triangle'),no:()=>note(150,0,.14,.2,'triangle'),win:()=>[523,659,784,1047,1319].forEach((f,i)=>note(f,i*.11,.6))};

/* ---------- moving between screens ---------- */
let toastT;const toast=s=>{$('toast').textContent=s;$('toast').classList.add('on');clearTimeout(toastT);toastT=setTimeout(()=>$('toast').classList.remove('on'),2600)};
const openTable=()=>{$('home').hidden=true;$('play').hidden=false;$('ttl').textContent=G.name;status();measure()};
const goHome=()=>{G=null;$('play').hidden=true;$('home').hidden=false;home()};
const refresh=()=>{document.documentElement.dataset.look=S.look;sprites={};if(G)draw();else home()};
const label=(e,t,s)=>{e.textContent=t;const m=document.createElement('small');m.textContent=s;e.append(m)};
// Fills in the parts of the home screen that work the same way in both games
const homeText=(daily,wins,part)=>{const g=S.games.daily,mid=g&&g.key===dayKey()&&g.undo.length,k=streakNow();
 label($('day'),mid?'Continue '+daily:daily[0].toUpperCase()+daily.slice(1),mid&&part?part(g):S.lastDaily===dayKey()?'Finished today. Play it again':'A new one every day');
 $('streak').textContent=k>1?k+' days in a row':wins};

/* ---------- dialogs ---------- */
let locked=false;
const closeBox=()=>{$('veil').hidden=true};
const dialog=(h,p,btns,o={})=>{locked=!!o.lock;const b=$('box');b.innerHTML='';
 if(o.art){const c=document.createElement('canvas');b.append(c);setTimeout(()=>fan(c,o.art))}
 const H2=document.createElement('h2');H2.textContent=h;b.append(H2);for(const x of p?[].concat(p):[]){const e=document.createElement('p');e.textContent=x;b.append(e)}
 if(o.body)b.append(o.body);
 const col=document.createElement('div');col.className='col';btns.forEach(([t,f,m])=>{const e=document.createElement('button');e.textContent=t;if(m)e.className='main';e.onclick=()=>{closeBox();f&&f()};col.append(e)});b.append(col);$('veil').hidden=false};
const choices=(e,list,get,set)=>{e.textContent='';for(const[k,t,s]of list){const b=document.createElement('button');b.textContent=t;if(s){const m=document.createElement('small');m.textContent=s;b.append(m)}const mark=()=>{b.className=get()===k?'on':'';b.setAttribute('aria-pressed',get()===k)};b.mark=mark;mark();b.onclick=()=>{set(k);[...e.children].forEach(x=>x.mark())};e.append(b)}};
// SWITCHES comes from the game: [key in S, title, explanation]
const settings=()=>{const d=document.createElement('div');
 for(const[k,t,s]of[['sound','Sound',''],...SWITCHES]){
  const r=document.createElement('div'),l=document.createElement('span'),b=document.createElement('button');r.className='row';l.textContent=t;if(s){const m=document.createElement('small');m.textContent=s;l.append(m)}
  const set=()=>{b.textContent=S[k]?'On':'Off';b.className=S[k]?'on':'';b.setAttribute('aria-label',t+(S[k]?' on':' off'))};set();b.onclick=()=>{S[k]=!S[k];set();save();refresh()};r.append(l,b);d.append(r)}
 const L=document.createElement('div');L.className='three looks';choices(L,[['green','Green'],['light','Light green'],['dark','Dark green'],['brown','Brown']],()=>S.look,k=>{S.look=k;save();refresh()});
 d.append(L);dialog('Settings','',[['Done',null,1]],{body:d})};

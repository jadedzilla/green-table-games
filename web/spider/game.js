/* ---------- Green Table Spider: rules, cards and table ---------- */
const S=loadSave({suits:1,level:{1:1,2:1,4:1},four:false,won:0});
const THING='deal',SWITCHES=[['dim','Shade blocked cards','Cards you can move stay bright'],['four','Four-colour suits','Green clubs and orange diamonds']];
const extras=()=>G.mode=='level'?[['Skip to the next deal',()=>{const s=G.suits;delete S.games[G.slot];S.suits=s;S.level[s]=G.key+1;start('level')}]]:[];

/* ---------- deals. Every number here is a deal that web/spider/tools/solve.cpp has won ---------- */
const SEEDS=/*SEEDS*/{1:[1],2:[1],4:[4]}/*END*/;
// card = [rank 1-13, suit 0-3, face up, id]
const freshDeal=(seed,suits)=>{
 const b=[],r=rng(seed);for(let d=0;d<8;d++)for(let k=1;k<=13;k++)b.push([k,d%suits]);
 mixUp(b,r);
 const c=b.map((x,i)=>[x[0],x[1],0,i]),cols=[...Array(10)].map(()=>[]);
 for(let i=0;i<54;i++)cols[i%10].push(c[i]);
 cols.forEach(q=>q[q.length-1][2]=1);
 return{cols,stock:[0,1,2,3,4].map(p=>c.slice(54+p*10,64+p*10)),done:[],undo:[]};
};

/* ---------- rules ---------- */
const last=a=>a[a.length-1];
// how many cards at the end of a column move as one: same suit, counting down
const runOf=c=>{if(!c.length)return 0;let n=1;while(n<c.length){const a=c[c.length-n-1],b=c[c.length-n];if(!a[2]||a[1]!==b[1]||a[0]!==b[0]+1)break;n++}return n};
const fits=(g,f,t,n)=>{const c=g.cols[f],d=g.cols[t];return f!==t&&n>0&&n<=runOf(c)&&(!d.length||last(d)[0]===c[c.length-n][0]+1)};
const turnUp=(g,i)=>{const c=last(g.cols[i]);if(c&&!c[2]){c[2]=1;return 1}return 0};
const sweep=(g,i)=>{const c=g.cols[i];if(runOf(c)<13||last(c)[0]!==1)return 0;g.done.push(c.splice(-13));return{i,up:turnUp(g,i)}};
const unsweep=(g,s)=>{if(s.up)last(g.cols[s.i])[2]=0;g.cols[s.i].push(...g.done.pop())};
const doMove=(g,f,t,n)=>{g.cols[t].push(...g.cols[f].splice(-n));const o={f,t,n};o.s=sweep(g,t);o.up=turnUp(g,f);g.undo.push(o);return o};
const inPlay=g=>g.cols.reduce((n,c)=>n+c.length,0);
const canDeal=g=>g.stock.length>0&&(g.cols.every(c=>c.length)||inPlay(g)<10);
const doDeal=g=>{const p=g.stock.pop();p.forEach((c,i)=>{c[2]=1;g.cols[i].push(c)});const o={deal:1,s:[]};for(let i=0;i<10;i++){const s=sweep(g,i);if(s)o.s.push(s)}g.undo.push(o);return o};
const undoOne=g=>{const o=g.undo.pop();if(!o)return;
 if(o.deal){[...o.s].reverse().forEach(s=>unsweep(g,s));g.stock.push(g.cols.map(c=>{const k=c.pop();k[2]=0;return k}))}
 else{if(o.up)last(g.cols[o.f])[2]=0;if(o.s)unsweep(g,o.s);g.cols[o.f].push(...g.cols[o.t].splice(-o.n))}
 return o};
const wonGame=g=>g.done.length===8;
// Every legal move worth suggesting, best first
const ideas=g=>{const out=[];
 g.cols.forEach((c,f)=>{const R=runOf(c);for(let n=1;n<=R;n++){
  const head=c[c.length-n],under=c[c.length-n-1],whole=n===c.length,shows=under&&!under[2];
  g.cols.forEach((d,t)=>{if(!fits(g,f,t,n))return;
   const top=last(d),same=top&&top[1]===head[1];let v=0;
   if(n<R){ // splitting a run only helps when it makes a longer one
    const len=same?runOf(d)+n:0;if(len<=R)return;v=20+len}
   else if(!top){if(whole)return;v=(shows?26:6)-(under&&under[2]&&under[0]===head[0]+1?12:0)+n*.2-(c.length-n)*.4}
   else{
    if(!same&&under&&under[2]&&under[0]===head[0]+1)return; // sideways, gains nothing
    v=(same?50+(runOf(d)+n)*2:14)+(shows?22-(c.length-n)*1.5:0)+(whole?24:0)+(under&&under[2]&&under[0]!==head[0]+1?5:0)-(same?0:n*.5)+head[0]*.1}
   if(v>0)out.push({f,t,n,v})})}});
 return out.sort((a,b)=>b.v-a.v)};
const anyMove=g=>g.cols.some((c,f)=>{const R=runOf(c);for(let n=1;n<=R;n++)for(let t=0;t<10;t++)if(fits(g,f,t,n)&&(g.cols[t].length||n<c.length))return true;return false});
// Where a tapped card goes: longest matching suit, then any card it fits, then an empty column
const bestSpot=(g,f,n)=>{let b=-1,bv=-1;const c=g.cols[f],head=c[c.length-n];for(let k=1;k<10;k++){const t=(f+k)%10,d=g.cols[t];if(!fits(g,f,t,n))continue;if(!d.length&&n===c.length)continue;
 const v=!d.length?0:last(d)[1]===head[1]?100+runOf(d):10;if(v>bv){bv=v;b=t}}return b};

/* ---------- card art ---------- */
const RED='#d3221f',GRN='#14803c',GOLD='#f0b93a',ORG='#d9730a',RATIO=1.42;
const RANK=['','A','2','3','4','5','6','7','8','9','10','J','Q','K'];
// 0 spade, 1 heart, 2 club, 3 diamond, drawn in a box from -50 to 50
const PIP=['M0-48C10-28 44-12 44 14C44 34 18 40 6 24Q8 40 20 48H-20Q-8 40-6 24C-18 40-44 34-44 14C-44-12-10-28 0-48Z',
 'M0 46C-12 26-46 6-46-18C-46-46-10-50 0-24C10-50 46-46 46-18C46 6 12 26 0 46Z',
 'M-7 20C-16 38-46 34-46 10C-46-10-26-14-18-10C-32-30-18-48 0-48C18-48 32-30 18-10C26-14 46-10 46 10C46 34 16 38 7 20Q8 38 20 48H-20Q-8 38-7 20Z',
 'M0-50Q16-22 38 0Q16 22 0 50Q-16 22-38 0Q-16-22 0-50Z'];
const suitColour=s=>S.four?['#16202b',RED,GRN,ORG][s]:s%2?RED:'#16202b';
const fillP=(g,d,c)=>{g.fillStyle=c;g.fill(new Path2D(d))};
const lineP=(g,d,c,w)=>{g.strokeStyle=c;g.lineWidth=w;g.lineCap=g.lineJoin='round';g.stroke(new Path2D(d))};
const both=(g,d,c,w=3)=>{fillP(g,d,c);lineP(g,d,INK,w)};
// one flat colour: printed on the card, not carved like the tiles
const pip=(g,s,x,y,size)=>{g.save();g.translate(x,y);g.scale(size/100,size/100);fillP(g,PIP[s],suitColour(s));g.restore()};
// Jack, Queen and King: head and shoulders, drawn from -50 to 50
const court=(g,r,s,x,y,size)=>{const c=suitColour(s),skin='#f6cfa4',hair=r===13?'#f4efe2':r===12?'#8a3d17':'#c9812b';
 g.save();g.translate(x,y);g.scale(size/100,size/100);
 if(r===12)both(g,'M-24-14Q-34 12-28 34H28Q34 12 24-14Z',hair);
 if(r===11)both(g,'M-22-14Q-28 8-20 16H20Q28 8 22-14Z',hair);
 both(g,'M-48 50Q-46 24-14 18H14Q46 24 48 50Z',c);
 both(g,'M-16 18L0 38L16 18L10 12H-10Z',r===11?'#fdf8ec':GOLD);
 both(g,'M-19-16H19V-2Q18 20 0 21Q-18 20-19-2Z',skin);
 if(r===13)both(g,'M-20-6Q-22 34 0 38Q22 34 20-6Q16 4 8 4Q0-1-8 4Q-16 4-20-6Z',hair);
 lineP(g,'M-8-5V-3M8-5V-3',INK,4.500);lineP(g,r===13?'M-4 13H4':'M-6 9Q0 13 6 9',r===13?INK:'#a52a1c',3);
 if(r===11){both(g,'M-26-14Q-30-38 0-40Q30-38 26-14Q0-22-26-14Z',c);both(g,'M16-26Q30-52 44-44Q42-26 20-20Z',GOLD)}
 else if(r===12){both(g,'M-22-14L-26-38L-12-28L0-46L12-28L26-38L22-14Q0-20-22-14Z',GOLD);g.fillStyle=RED;g.beginPath();g.arc(0,-26,4,0,7);g.fill()}
 else{both(g,'M-24-14L-30-46L-14-32L0-50L14-32L30-46L24-14Q0-21-24-14Z',GOLD);g.fillStyle=RED;for(const k of[-13,0,13]){g.beginPath();g.arc(k,-23+Math.abs(k)*.15,3.6,0,7);g.fill()}}
 g.restore()};
const web=(g,x,y,R)=>{g.save();g.translate(x,y);let d='';const n=8,pt=(k,r)=>{const a=k*Math.PI*2/n+Math.PI/8;return(Math.cos(a)*r).toFixed(1)+' '+(Math.sin(a)*r*1.18).toFixed(1)};
 for(let k=0;k<n;k++)d+='M0 0L'+pt(k,R);
 for(const f of[.34,.64,.94]){d+='M'+pt(0,R*f);for(let k=1;k<=n;k++)d+='Q'+pt(k-.5,R*f*.74)+' '+pt(k,R*f)}
 lineP(g,d,'#f7d9b8',Math.max(1,R*.05));g.restore()};
// Cel shaded: flat tones, an ink line round the outside only, and a hard shadow
const makeCard=(r,s,up,CW,dim)=>{
 const CH=CW*RATIO,p=Math.ceil(CW*.12),c=document.createElement('canvas');c.width=Math.ceil(CW+2*p);c.height=Math.ceil(CH+2*p);
 const g=c.getContext('2d'),o=Math.max(1.2,CW*.022),W=CW-o,H=CH-o,R=W*.1;g.translate(p+o/2,p+o/2);
 rr(g,W*.035,W*.035,W,H,R);g.fillStyle='rgba(8,24,18,.4)';g.fill();
 rr(g,0,0,W,H,R);g.fillStyle=up?'#d3dedb':'#8f1f12';g.fill();
 g.save();g.clip();const b=W*.045;rr(g,-b*2,-b*2,W+b,H+b,R);g.fillStyle=up?'#fff':'#c8321f';g.fill();g.restore();
 if(up){
  const col=suitColour(s),t=RANK[r];g.fillStyle=col;g.textBaseline='alphabetic';g.textAlign='left';
  const fs=W*.52;g.font=`700 ${fs}px Atk,sans-serif`;const w=g.measureText(t).width,max=W*.5,k=Math.min(1,max/w);
  g.save();g.translate(W*.075,W*.45);g.scale(k,1);g.fillText(t,0,0);g.restore();
  pip(g,s,W*.755,W*.265,W*.35);
  if(r>10)court(g,r,s,W*.485,H-W*.45,W*.8);else pip(g,s,W*.49,H-W*.45,W*(r===1?.78:.66));
 }else{const m=W*.09;rr(g,m,m,W-2*m-b*.5,H-2*m-b*.5,R*.6);g.strokeStyle='#f7d9b8';g.lineWidth=Math.max(1,W*.025);g.stroke();web(g,W/2-b*.25,H/2-b*.25,W*.36)}
 rr(g,0,0,W,H,R);g.strokeStyle=INK;g.lineWidth=o;g.stroke();
 if(dim){rr(g,0,0,W,H,R);g.fillStyle='rgba(10,30,34,.3)';g.fill()}
 c.pad=p;return c;
};
const sprite=(c,dim)=>{const k=c[2]?c[0]+'-'+c[1]+(dim?'d':''):'b';return sprites[k]||(sprites[k]=makeCard(c[0],c[1],c[2],W,dim))};

/* ---------- table ---------- */
let upMap=new Map();
let W=60,H=85,T={x:0,y:0,w:1,h:1},K={x:0,y:0,w:1,h:1},colX=[],spots=new Map(),view=new Map(),blocked=new Set(),hintNow=null,hintAt=0,drag=null,shake=null,mini=.5;
const rect=e=>{const a=e.getBoundingClientRect(),b=cv.getBoundingClientRect();return{x:(a.left-b.left)*dpr,y:(a.top-b.top)*dpr,w:a.width*dpr,h:a.height*dpr}};
// Works out where every card belongs: id -> [x, y, scale, stacking order]
const place=()=>{
 spots=new Map();blocked=new Set();
 const m=T.w<600*dpr?5*dpr:12*dpr,avail=T.h-m-10*dpr-H;
 G.cols.forEach((c,i)=>{
  const nd=c.filter(k=>!k[2]).length,nu=Math.max(0,c.length-nd-1);let dn=W*.22,up=W*.56;
  if(nd*dn+nu*up>avail){dn=Math.max(W*.1,Math.min(dn,(avail-nu*up)/Math.max(1,nd)));if(nd*dn+nu*up>avail)up=Math.max(W*.12,(avail-nd*dn)/Math.max(1,nu))}
  let y=T.y+m;const R=runOf(c);
  c.forEach((k,j)=>{spots.set(k[3],[colX[i],y,1,j]);if(k[2]&&j<c.length-R)blocked.add(k[3]);y+=k[2]?up:dn});
 });
 const mw=W*mini,mh=mw*RATIO,sx=p=>rack.above?K.x+p*mw*.3:K.x+K.w-mw-(G.stock.length-1-p)*mw*.26,sy=rack.above?K.y:K.y+(K.h-mh)/2;
 G.stock.forEach((p,i)=>p.forEach((k,j)=>spots.set(k[3],[sx(i),sy,mini,i*10+9-j])));
 G.done.forEach((p,i)=>p.forEach((k,j)=>spots.set(k[3],[...doneSpot(i),mini,i*13+12-j])));
};
// Finished runs each have their own place, never overlapping: eight in a row, or two rows of four, beside or below the pack
const doneSpot=i=>{const mw=W*mini,mh=mw*RATIO,rows=8/rack.per,all=rows*mh+(rows-1)*mw*.1,y=rack.above?K.y+K.h-all:K.y+(K.h-all)/2;return[K.x+i%rack.per*mw*1.1,y+Math.floor(i/rack.per)*(mh+mw*.1)]};
const RACKS=[{per:8,across:11.05,down:1.42},{per:4,across:6.65,down:2.94},{per:4,across:4.3,down:4.6,above:true}]; // sizes in card widths, pack included
let rack=RACKS[0];
const PACE=1.8; // how slowly cards move: 1 is brisk, 2 takes twice as long
const now=()=>performance.now();
const ease=q=>1-(1-q)**3;
const shown=(id,t)=>{const v=view.get(id),s=spots.get(id);if(!v||t>=v.t0+v.ms)return s;const q=t<=v.t0?0:ease((t-v.t0)/v.ms);return[v.x+(s[0]-v.x)*q,v.y+(s[1]-v.y)*q,v.s+(s[2]-v.s)*q,s[3]]};
// Re-lay the table; every card that has a new place glides there. delay(id) staggers them.
const settle=(ms=230,delay=()=>0)=>{
 const t=now(),old=new Map();spots.forEach((_,id)=>old.set(id,shown(id,t)));const wasUp=upMap;place();upMap=ups();
 spots.forEach((s,id)=>{const o=old.get(id);if(!o)return;const flip=wasUp.get(id)!==upMap.get(id),d=delay(id)*PACE;
  if(flip||Math.abs(o[0]-s[0])+Math.abs(o[1]-s[1])>.5||Math.abs(o[2]-s[2])>.01)view.set(id,{x:o[0],y:o[1],s:o[2],t0:t+d,ms:ms*PACE,flip,moved:Math.abs(o[0]-s[0])>W*.3||Math.abs(o[2]-s[2])>.01});else view.delete(id)});
 kick()};
const cards=()=>[...G.cols,...G.stock,...G.done].flat();
const ups=()=>{const m=new Map();G&&cards().forEach(c=>m.set(c[3],c[2]));return m};
const measure=()=>{
 if(!G||$('play').hidden)return;
 dpr=Math.min(3,window.devicePixelRatio||1);const r=cv.getBoundingClientRect(),nw=Math.round(r.width*dpr),nh=Math.round(r.height*dpr);
 if(cv.width!==nw||cv.height!==nh){cv.width=nw;cv.height=nh}
 T=rect($('stage'));K=rect($('rack'));
 const m=(T.w<600*dpr?4:12)*dpr,gap=.07,old=W;
 W=Math.floor(Math.min((T.w-2*m)/(10+9*gap),T.h/4.6,130*dpr));H=W*RATIO;
 const step=Math.min(W*1.3,(T.w-2*m-W)/9),x0=T.x+(T.w-step*9-W)/2;colX=[...Array(10)].map((_,i)=>x0+i*step);
 const size=r=>Math.min(K.w/r.across,(K.h-6*dpr)/r.down);rack=RACKS.reduce((a,b)=>size(b)>size(a)?b:a);mini=Math.max(8,Math.min(size(rack),W))/W;
 if(W!==old)sprites={};
 view.clear();drag=null;place();upMap=ups();draw();
};
const slot=(x,y,w,a)=>{rr(cx,x,y,w,w*RATIO,w*.1);cx.globalAlpha=a;cx.fillStyle='rgba(4,30,20,.55)';cx.fill();cx.strokeStyle='#fdf8ec';cx.lineWidth=Math.max(1,1.5*dpr);cx.stroke();cx.globalAlpha=1};
const paint=(c,p,t,o={})=>{
 const v=view.get(c[3]);let k=1,face=c;
 if(v&&v.flip){const q=t<=v.t0?0:Math.min(1,(t-v.t0)/v.ms);k=Math.max(.04,Math.abs(1-2*q));if(q<.5)face=[c[0],c[1],c[2]?0:1,c[3]]}
 const im=sprite(face,!o.plain&&S.dim&&blocked.has(c[3])&&face[2]),s=p[2],w=im.width*s,h=im.height*s,pad=im.pad*s;let x=p[0];
 if(shake&&shake.ids.has(c[3])){const q=(t-shake.t0)/320;if(q<1)x+=Math.sin(q*20)*W*.06*(1-q)}
 if(s===1&&k===1)cx.drawImage(im,Math.round(x-pad),Math.round(p[1]-pad));else cx.drawImage(im,x-pad+w*(1-k)/2,p[1]-pad,w*k,h)};
const draw=()=>{raf=0;if(!G)return;
 const t=now();cx.clearRect(0,0,cv.width,cv.height);
 colX.forEach((x,i)=>slot(x,T.y+(T.w<600*dpr?5:12)*dpr,W,.5));
 for(let i=0;i<8;i++){const[x,y]=doneSpot(i);slot(x,y,W*mini,.4)}
 const move=[],held=drag&&drag.on?new Set(drag.cards.map(c=>c[3])):null,going=c=>{const v=view.get(c[3]);return v&&t<v.t0+v.ms};
 const pile=(p,only)=>p.forEach((c,j)=>{if(held&&held.has(c[3]))return;if(going(c)&&view.get(c[3]).moved){move.push(c);return}if(!only||j===only-1)paint(c,shown(c[3],t),t)});
 // in a pack only its top card shows
 G.stock.forEach(p=>pile(p,1));G.done.forEach(p=>pile(p,1));G.cols.forEach(c=>pile(c));
 if(hintNow){cx.globalAlpha=pulse(t,hintAt);
  if(hintNow.deal){const a=spots.get(last(G.stock)[0][3]);ring(a[0],a[1],W*mini,H*mini,W*.1,HINT,W*.07)}
  else{const c=G.cols[hintNow.f],d=G.cols[hintNow.t],a=spots.get(c[c.length-hintNow.n][3]),b=spots.get(last(c)[3]);ring(a[0],a[1],W,b[1]-a[1]+H,W*.1,HINT,W*.07);
   const e=d.length?spots.get(last(d)[3]):[colX[hintNow.t],T.y+(T.w<600*dpr?5:12)*dpr];ring(e[0],e[1],W,H,W*.1,'#ffd23f',W*.07)}
  cx.globalAlpha=1}
 move.sort((a,b)=>{const p=view.get(a[3]),q=view.get(b[3]);return(q.t0-p.t0)||spots.get(a[3])[3]-spots.get(b[3])[3]});
 // a finished run stacks up in the order the cards land
 move.forEach(c=>paint(c,shown(c[3],t),t,{plain:1}));
 if(held)drag.cards.forEach((c,j)=>paint(c,[drag.x-drag.dx,drag.y-drag.dy+drag.off[j],1],t,{plain:1}));
 let live=false;view.forEach((v,id)=>{if(t<v.t0+v.ms)live=true;else view.delete(id)});
 if(shake){if(t-shake.t0<320)live=true;else shake=null}
 if(live||(hintNow&&t-hintAt<2700))kick();
};
/* ---------- play ---------- */
Object.assign(SND,{drop:()=>{note(330,0,.08,.14,'triangle');note(494,.04,.1,.1,'triangle')},suit:()=>[659,784,988,1319].forEach((f,i)=>note(f,(.16+i*.09)*PACE,.5)),deal:()=>[...Array(10)].forEach((_,i)=>note(300+i*18,i*.045*PACE,.07,.09,'triangle'))});
const SUITN={1:'One suit',2:'Two suits',4:'Four suits'},HARD={1:'Easy',2:'Medium',4:'Hard'};
const slotOf=mode=>mode=='daily'?'daily':'s'+S.suits;
const levelSeed=(suits,n)=>SEEDS[suits][(n-1)%SEEDS[suits].length];
const dailySeed=(suits,key)=>{const[y,m,d]=key.split('-').map(Number),n=Math.round(Date.UTC(y,m-1,d)/864e5),L=SEEDS[suits];return L[(n*7+101)%L.length]};
const status=()=>{const n=G.done.length;$('left').textContent=n+' of 8 runs done';$('undo').disabled=!G.undo.length;$('deal').disabled=!G.stock.length;$('dealN').textContent=G.stock.length?'Deal ('+G.stock.length+')':'Deal'};
const start=(mode,again)=>{
 const id=again?G.slot:slotOf(mode),suits=again?G.suits:S.suits,daily=id=='daily',old=S.games[id],key=again?G.key:daily?dayKey():S.level[suits];
 const fresh=again||!old||old.key!==key||wonGame(old);
 if(fresh)G=Object.assign(freshDeal(daily?dailySeed(suits,key):levelSeed(suits,key),suits),{mode:daily?'daily':'level',slot:id,key,suits,name:daily?'Daily deal':'Deal '+key});else G=old;
 S.games[id]=G;hintNow=null;busy=false;save();
 openTable();
 if(fresh){ // deal the table out from the pack
  const t=now(),a=spots.get(last(G.stock)[0][3]);G.cols.forEach((c,i)=>c.forEach((k,j)=>view.set(k[3],{x:a[0],y:a[1],s:mini,t0:t+(j*10+i)*11*PACE,ms:240*PACE,moved:true,flip:k[2]===1})));SND.deal();kick()}
};
const swept=o=>{const list=o.deal?o.s:o.s?[o.s]:[];return list.length};
// after any move: glide cards, celebrate a finished run, look for a win
const after=(o,delay)=>{
 const n=swept(o);if(n){const ids=new Map();G.done.slice(-n).forEach((p,i)=>p.forEach((c,j)=>ids.set(c[3],160+i*200+(12-j)*38)));settle(300,id=>ids.has(id)?ids.get(id):delay?delay(id):0);SND.suit()}
 else settle(230,delay);
 status();if(wonGame(G))win();else{save();check()}
};
const tryMove=(f,t,n)=>{hintNow=null;const o=doMove(G,f,t,n);if(!o.s)SND.drop();after(o)};
const dealRow=()=>{if(busy||!G||!G.stock.length)return;hintNow=null;
 if(!canDeal(G)){SND.no();toast('Put a card in every empty column first');kick();return}
 const ids=new Map(last(G.stock).map((c,i)=>[c[3],i*45]));SND.deal();after(doDeal(G),id=>ids.get(id)||0)};
const undo=()=>{if(busy||!G||!G.undo.length)return;hintNow=null;const o=undoOne(G);settle(200);status();save();SND.pick();return o};
const hint=()=>{if(busy||!G)return;const o=ideas(G),b=o[0];
 // with cards still in the pack, dealing beats shuffling cards about for little gain
 if(b)hintNow=b;
 else if(G.stock.length&&canDeal(G)){hintNow={deal:1};toast('Nothing better to move. Deal a new row')}
 else if(G.stock.length){const t=G.cols.findIndex(c=>!c.length),f=G.cols.map((c,i)=>[c.length-runOf(c),i]).filter(a=>G.cols[a[1]].length>1).sort((a,b)=>b[0]-a[0])[0];if(f){const c=G.cols[f[1]],n=runOf(c);hintNow={f:f[1],t,n:n<c.length?n:1};toast('Fill the empty column, then deal')}}
 if(!hintNow){SND.no();return stuck()}
 hintAt=now();SND.pick();kick()};
const stuck=()=>dialog('No helpful moves left','Step back a few moves and try another way, or start this deal again. It can be won.',[['Undo last move',undo,1],['Restart this deal',()=>start(G.mode,true)],['Keep looking',null]]);
const check=()=>{if(!G.stock.length&&!anyMove(G)){busy=true;const g=G;setTimeout(()=>{if(G!==g)return;busy=false;stuck()},700)}};
const win=()=>{
 busy=true;const g=G,daily=g.mode=='daily';delete S.games[g.slot];S.won++;
 if(daily)dailyWon(g.key);else S.level[g.suits]=g.key+1;
 save();
 setTimeout(()=>{if(G!==g)return;SND.win();
  dialog(daily?'Daily deal done':g.name+' won',daily?comeBack('deal'):'All eight runs, King to Ace. '+(S.won>1?S.won+' games won so far.':'Your first win!'),
   [['Play deal '+S.level[S.suits],()=>start('level'),1],['Home',goHome]],{lock:1,art:g.done.slice(0,4).map((p,i)=>[13-i,p[0][1]])})},1150*PACE);
};

/* ---------- touch: tap a card to send it to its best spot, or drag it anywhere ---------- */
const pos=e=>{const r=cv.getBoundingClientRect();return[(e.clientX-r.left)*dpr,(e.clientY-r.top)*dpr]};
const inside=(x,y,a,w,h)=>x>=a[0]&&x<=a[0]+w&&y>=a[1]&&y<=a[1]+h;
const cardAt=(x,y)=>{for(let i=0;i<10;i++){const c=G.cols[i],g=W*.035;if(x<colX[i]-g||x>colX[i]+W+g)continue;for(let j=c.length-1;j>=0;j--){const a=spots.get(c[j][3]);if(y>=a[1]&&y<=a[1]+H)return[i,j]}}return null};
const nope=ids=>{SND.no();shake={ids:new Set(ids),t0:now()};kick()};
cv.addEventListener('pointerdown',e=>{
 if(busy||!G||drag||e.button>0)return;const[x,y]=pos(e);
 if(G.stock.length&&G.stock.some(p=>inside(x,y,spots.get(p[0][3]),W*mini,H*mini)))return dealRow();
 const h=cardAt(x,y);if(!h){if(hintNow){hintNow=null;kick()}return}
 const c=G.cols[h[0]],n=c.length-h[1],list=c.slice(h[1]),a=spots.get(list[0][3]);
 drag={id:e.pointerId,f:h[0],n,ok:n<=runOf(c)&&!!list[0][2],cards:list,x,y,x0:x,y0:y,dx:x-a[0],dy:y-a[1],off:list.map(k=>spots.get(k[3])[1]-a[1]),on:false};
 try{cv.setPointerCapture(e.pointerId)}catch(_){}
});
cv.addEventListener('pointermove',e=>{if(!drag||e.pointerId!==drag.id)return;const[x,y]=pos(e);drag.x=x;drag.y=y;
 if(!drag.on&&drag.ok&&Math.hypot(x-drag.x0,y-drag.y0)>9*dpr){drag.on=true;hintNow=null;SND.pick()}
 if(drag.on)kick()});
const drop=(e,cancel)=>{if(!drag||e.pointerId!==drag.id)return;const d=drag;drag=null;if(!G)return;
 if(d.on){
  // show the cards gliding from where they were let go
  const t=now();d.cards.forEach((c,j)=>view.set(c[3],{x:d.x-d.dx,y:d.y-d.dy+d.off[j],s:1,t0:t+1e6,ms:1,moved:true}));
  const mid=d.x-d.dx+W/2;let b=-1,bd=W*1.15;if(!cancel)for(let i=0;i<10;i++){const q=Math.abs(colX[i]+W/2-mid);if(q<bd&&fits(G,d.f,i,d.n)){bd=q;b=i}}
  if(Math.abs(colX[d.f]+W/2-mid)<bd)b=-1;
  if(b>=0)tryMove(d.f,b,d.n);else settle(200);
  return}
 if(cancel)return;
 if(!d.ok)return nope(d.cards.map(c=>c[3]));
 const b=bestSpot(G,d.f,d.n);if(b<0)return nope(d.cards.map(c=>c[3]));tryMove(d.f,b,d.n)};
cv.addEventListener('pointerup',e=>drop(e));cv.addEventListener('pointercancel',e=>drop(e,true));

/* ---------- home screen and help ---------- */
const fan=(c,list)=>{const o=openCanvas(c);if(!o)return;const{g,w,h}=o,n=list.length,tw=Math.min(h*.56,w/(n*.72+.6));
 list.forEach(([k,s],i)=>{const u=i-(n-1)/2,im=makeCard(k,s,1,tw);g.save();g.translate(w/2+u*tw*.72,h*.47+u*u*tw*.03);g.rotate(u*.09);g.drawImage(im,-tw/2-im.pad,-tw*RATIO/2-im.pad);g.restore()})};
// loose cards heaped along the bottom
const pile=()=>{const o=heap(11.5,6.4,.284,[.86,.7,.58,.66]);if(!o)return;const{g,tw,floor}=o,th=tw*RATIO,R=rng(11);
 for(let j=3;j>=0;j--)for(let i=0;i<o.cols;i++){if(o.high(i)<=j)continue;const up=R()<.72,im=makeCard(1+(R()*13|0),R()*4|0,up,tw);g.save();g.translate((i+.4+R()*.2)*tw-tw*.1*(j%2),floor-th*j*.56);g.rotate((R()-.5)*.55);g.drawImage(im,-tw/2-im.pad,-th/2-im.pad);g.restore()}};
const howTo=()=>dialog('How to play',['Stack cards in order going down, like a 7 on an 8. Tap a card to move it to the best spot, or drag it where you like. Cards of the same suit in order move together.','A full run from King to Ace in one suit leaves the table. Finish eight runs to win. When you run out of moves, tap Deal for a new row.','Hints and undos are free and never run out.'],[['Got it',null,1]],{art:[[13,0],[12,0],[11,0],[10,0],[9,0]]});
const home=()=>{const n=S.level[S.suits],lv=S.games['s'+S.suits],mid=lv&&lv.key===n&&lv.undo.length;
 label($('go'),(mid?'Continue deal ':'Play deal ')+n,SUITN[S.suits]+', '+HARD[S.suits].toLowerCase());
 choices($('suits'),[1,2,4].map(k=>[k,SUITN[k],HARD[k]]),()=>S.suits,k=>{S.suits=k;save();home()});
 homeText('daily deal',S.won?S.won+(S.won>1?' games won so far':' game won so far'):'',g=>SUITN[g.suits]);
 fan($('fan'),[[1,0],[13,1],[12,S.suits>2?2:0],[11,S.suits>2?3:1],[10,0]]);pile()};

$('deal').onclick=dealRow;
// for the tests
window.GS={SEEDS,freshDeal,fits,runOf,doMove,doDeal,canDeal,undoOne,ideas,anyMove,wonGame,bestSpot,makeCard,S,spots:()=>spots,settled:()=>!view.size,get G(){return G},get W(){return W},get H(){return H},get dpr(){return dpr},measure:()=>measure(),status:()=>status()};

// node tests/mahjong.js [shot-dir] : checks every layout, plays boards to the end, takes screenshots
const {chromium}=require('playwright'),shared=require('./shared');const out=process.argv[2];
(async()=>{const URL=await shared.serve('mahjong'),b=await chromium.launch();let bad=0;const ok=(c,m)=>{if(!c){bad++;console.log('FAIL',m)}else console.log('ok  ',m)};
const open=async(w,h,s=1.5)=>{const c=await b.newContext({viewport:{width:w,height:h},deviceScaleFactor:s,hasTouch:true});const p=await c.newPage();p.on('pageerror',e=>{bad++;console.log('PAGEERROR',e.message)});await p.goto(URL);await p.waitForTimeout(400);return p};
const layouts=async()=>{const p=await open(800,1280);
const r=await p.evaluate(()=>{const o=[];HM.LAYOUTS.concat(HM.LAYOUTS).forEach(([n,f],k)=>{const N0=HM.LAYOUTS.length,li=k%N0,tall=k>=N0,T=HM.deal(li,1,0,tall),e=[];if(tall)n+=' (tall)';if(T.length%2)e.push('odd');
 T.forEach((a,i)=>T.forEach((b,j)=>{if(i<j&&a[2]==b[2]&&Math.abs(a[0]-b[0])<2&&Math.abs(a[1]-b[1])<2)e.push('overlap '+a+' / '+b)}));
 T.forEach(a=>{if(a[2]&&!T.some(b=>b[2]==a[2]-1&&Math.abs(a[0]-b[0])<2&&Math.abs(a[1]-b[1])<2))e.push('floating '+a)});
 let t0=performance.now();if(!e.length)for(let s=1;s<=40;s++){const D=HM.deal(li,s*31,0,tall),N=HM.link(D);
  // replay: partly play greedily, then reshuffle, and solve via constructed order
  const al=i=>D[i][4]===1,R=HM.rng(s);
  for(;;){const f=D.map((_,i)=>i).filter(i=>al(i)&&HM.isFree(N,al,i));let m;for(const a of f){m=f.find(c=>c!=a&&D[c][3]==D[a][3]);if(m!==undefined){D[a][4]=D[m][4]=0;break}}if(m===undefined){if(!D.some(t=>t[4]))break;const before=D.filter(t=>t[4]).map(t=>t[3]).sort().join();HM.reshuffle(D,R);if(before!=D.filter(t=>t[4]).map(t=>t[3]).sort().join())e.push('faces changed');N.length=0;N.push(...HM.link(D))}}}
 o.push([n,T.length,e.slice(0,3),Math.round((performance.now()-t0)/40)])});return o});
const u=await p.evaluate(()=>{const f=HM.rng(7919),b=Array(10).fill(0);for(let i=0;i<50000;i++)b[f()*10|0]++;return b});ok(u.every(n=>n>4700&&n<5300),'random numbers are even');
r.forEach(x=>ok(!x[2].length,`${x[0]} ${x[1]} tiles, 40 deals finished, ${x[3]}ms each ${x[2]}`));
};
const shot=async(p,n)=>out&&p.screenshot({path:`${out}/${n}.png`});
const playOut=async(p,max=999)=>{for(let k=0;k<max;k++){const q=await p.evaluate(()=>{const G=HM.G;if(!G||!G.tiles.some(t=>t[4]))return'done';const o=HM.pairs();if(!o.length)return'stuck';const c=document.getElementById('c').getBoundingClientRect();return o[0].map(i=>{const a=HM.at(i);return[c.left+(a[0]+HM.W/2)/HM.dpr,c.top+(a[1]+HM.H/2)/HM.dpr]})});
 if(q=='done')return'done';if(q=='stuck'){await p.waitForTimeout(900);await shot(p,'stuck');await p.click('text=Shuffle and keep going');await p.waitForTimeout(50);continue}
 for(const[x,y]of q)await p.touchscreen.tap(x,y)}return'part'};
const whole=(p,tag,sb)=>shared.whole(p,ok,tag,sb);
const flow=async()=>{const p=await open(800,1280);await shot(p,'home-p');await whole(p,'fire-p');
await p.click('#go');await p.waitForTimeout(500);await shot(p,'how');await p.click('text=Got it');await p.waitForTimeout(1100);await shot(p,'l1');
ok(await playOut(p)=='done','level 1 played with real taps');await p.waitForTimeout(1200);await shot(p,'win');
ok(await p.evaluate(()=>HM.S.level)==2,'advanced to level 2');
await p.click('text=Play level 2');await p.waitForTimeout(1200);await playOut(p,4);
const n=()=>p.evaluate(()=>HM.G.tiles.filter(t=>t[4]).length);const a=await n();await p.click('#undo');ok(await n()==a+2,'undo');
await p.click('#mix');await p.waitForTimeout(1100);ok(await n()==a+2,'shuffle keeps tiles');await p.click('#hint');await p.waitForTimeout(3000);await shot(p,'hint');
const st=await p.evaluate(()=>JSON.stringify(HM.G.tiles));await p.reload();await p.waitForTimeout(300);await p.click('#go');ok(await p.evaluate(()=>JSON.stringify(HM.G.tiles))==st,'game resumes after restart');
};
const levels=async(from,to)=>{const p=await open(800,1280);await p.evaluate(n=>{HM.S.level=n;HM.S.seen=true},from);await p.click('#go');await p.waitForTimeout(100);
for(let L=from;L<=to;L++){ok(await playOut(p)=='done','level '+L+' finished');await p.waitForTimeout(900);if(L<to)await p.click('text=Play level '+(L+1));await p.waitForTimeout(100);if([3,6].includes(L)){await p.waitForTimeout(1100);await shot(p,'l'+(L+1))}}
};
const daily=async()=>{const p=await open(800,1280);await p.click('#day');await p.waitForTimeout(1200);await shot(p,'daily-p');ok(await playOut(p)=='done','daily finished');await p.waitForTimeout(900);ok(await p.evaluate(()=>HM.S.streak)==1,'streak');
};
const wide=async()=>{const q=await open(1280,800);await shot(q,'home-l');await whole(q,'fire-l');await q.evaluate(()=>{HM.S.level=12;HM.S.seen=true});await q.click('#go');await q.waitForTimeout(1200);await playOut(q,3);await q.waitForTimeout(700);await shot(q,'l12-l');
await q.evaluate(()=>{HM.S.look='blue'});await q.click('#opt');await q.click('#box >> text=Settings');await q.click('#box >> text="Red"');await shot(q,'settings');await q.click('text=Done');await shot(q,'light');
ok(await q.evaluate(()=>onBack())===true&&await q.evaluate(()=>onBack())===false,'back button');
const s=await b.newPage({viewport:{width:860,height:1360}});await s.goto(q.url());await s.waitForTimeout(300);await s.evaluate(()=>{document.body.innerHTML='';document.body.style.cssText='background:#1a5a39;overflow:auto';for(let i=0;i<42;i++)document.body.append(HM.makeTile(i,90,120))});await shot(s,'tiles');
};
// Pixel 9 Pro: 1280x2856, camera hole at the top (left when turned), round corners
const pixel=async()=>{const clear=async(p,n,t,r,b,l)=>{const o=await p.evaluate(([t,r,b,l])=>{const bad=[],W=innerWidth,H=innerHeight;
  document.querySelectorAll('button,h1,#ttl,#left,#box').forEach(e=>{const q=e.getBoundingClientRect();if(q.width&&(q.left<l||q.top<t||q.right>W-r||q.bottom>H-b))bad.push((e.id||e.textContent)+' '+[q.left,q.top,q.right,q.bottom].map(Math.round))});
  const G=HM.G;if(G&&!document.getElementById('play').hidden){const c=document.getElementById('c').getBoundingClientRect();G.tiles.forEach((u,i)=>{const a=HM.at(i),x=c.left+a[0]/HM.dpr,y=c.top+a[1]/HM.dpr,w=HM.W*1.13/HM.dpr,h=(HM.H+HM.W*.13)/HM.dpr;if(x<l||y<t||x+w>W-r||y+h>H-b)bad.push('tile '+i)})}return bad.slice(0,4)},[t,r,b,l]);ok(!o.length,n+' inside safe area '+o.join(' | '))};
 for(const[w,h,I,tag]of[[427,952,[52,0,16,0],'p'],[952,427,[15,0,16,52],'l']]){const m=await open(w,h,3);await m.evaluate(I=>setSafe(...I),I);await m.waitForTimeout(200);await clear(m,'home-'+tag,...I);await shot(m,'px-home-'+tag);await whole(m,'pixel-'+tag,I[2]);
  for(const L of[1,8,12,14]){await m.evaluate(L=>{HM.S.seen=true;HM.S.level=L},L);await m.click('#go');await m.waitForTimeout(1300);await clear(m,'level '+L+'-'+tag,...I);await shot(m,'px-l'+L+'-'+tag);
   if(L==14){await m.click('#opt');await m.click('#box >> text=Settings');await clear(m,'settings-'+tag,...I);await shot(m,'px-set-'+tag);await m.click('text=Done');await m.click('#opt');await clear(m,'menu-'+tag,...I);await m.click('#box >> text=How to play');await clear(m,'how-'+tag,...I);await shot(m,'px-how-'+tag);await m.click('text=Got it')}
   await m.click('#back')}}};
const brown=async()=>{const p=await open(800,1280);await shared.brown(p,ok,n=>shot(p,n))};
await Promise.all([brown(),layouts(),flow(),levels(2,6),levels(7,10),levels(11,14),levels(40,41),daily(),wide(),pixel()]);
await b.close();console.log(bad?bad+' problems':'ALL PASSED');process.exit(bad?1:0)})();

// node tests/spider.js <screenshot folder>
const{chromium}=require('playwright'),shared=require('./shared'),fs=require('fs'),path=require('path'),SH=process.argv[2]||'shots';fs.mkdirSync(SH,{recursive:true});
let bad=0;
const ok=(c,n)=>{if(!c)bad++;console.log((c?'ok ':'FAIL ')+n)};
(async()=>{const URL=await shared.serve('spider'),b=await chromium.launch();
const open=async(w,h,o={})=>{const c=await b.newContext({viewport:{width:w,height:h},deviceScaleFactor:o.d||1,hasTouch:true});const p=await c.newPage();p.on('pageerror',e=>ok(false,'page error '+e.message));p.on('console',m=>m.type()=='error'&&ok(false,'console '+m.text()));if(o.save)await p.addInitScript(s=>{if(!localStorage.getItem('green-table-spider'))localStorage.setItem('green-table-spider',JSON.stringify(s))},o.save);await p.goto(URL);await p.waitForTimeout(250);return p};
const shot=(p,n)=>p.screenshot({path:`${SH}/${n}.png`});
const still=p=>p.waitForFunction(()=>GS.settled(),null,{timeout:8000});
const at=(p,col,up)=>p.evaluate(([col,up])=>{const c=GS.G.cols[col],k=c[c.length-1-up],a=GS.spots().get(k[3]),r=document.getElementById('c').getBoundingClientRect();return[r.left+(a[0]+GS.W/2)/GS.dpr,r.top+(a[1]+GS.H*.12)/GS.dpr]},[col,up]);
// every shipped deal is played to a win through the game's own rules, then undone back to the start
const deals=async k=>{const p=await open(800,1280),sol=fs.readFileSync(path.join(__dirname,`../web/spider/deals-${k}.txt`),'utf8').trim().split('\n');
 const r=await p.evaluate(([k,sol])=>{const o={n:0,fail:[],undo:0,dup:0};sol.forEach((l,i)=>{const[s,...m]=l.split(' ');if(+s!==GS.SEEDS[k][i])o.fail.push('order '+s);const g=GS.freshDeal(+s,k),a=JSON.stringify(g),all=new Set([...g.cols,...g.stock].flat().map(c=>c[3]));if(all.size!==104)o.dup++;
  for(const x of m){if(x=='D'){if(!GS.canDeal(g)){o.fail.push(s+' deal');return}GS.doDeal(g)}else{const[f,t,n]=x.split(',').map(Number);if(!GS.fits(g,f,t,n)){o.fail.push(s+' '+x);return}GS.doMove(g,f,t,n)}}
  if(!GS.wonGame(g)||g.cols.flat().length)o.fail.push(s+' not won');while(g.undo.length)GS.undoOne(g);if(JSON.stringify(g)===a)o.undo++;o.n++});return o},[k,sol]);
 ok(!r.fail.length&&r.n===sol.length&&r.n>150,`${r.n} deals with ${k} suit(s) can all be won ${r.fail.slice(0,3)}`);ok(r.undo===r.n,`${k}: undo returns every deal to its start`);ok(!r.dup,`${k}: 104 different cards`);
 // hints alone: only legal moves, and they never go round in circles
 const h=await p.evaluate(k=>{let won=0,ill=0,loop=0;for(let i=0;i<40;i++){const g=GS.freshDeal(GS.SEEDS[k][i],k);let n=0;for(;n<600;n++){const m=GS.ideas(g)[0];if(m){if(!GS.fits(g,m.f,m.t,m.n)){ill++;break}GS.doMove(g,m.f,m.t,m.n)}else if(GS.canDeal(g))GS.doDeal(g);else break;if(GS.wonGame(g)){won++;break}}if(n===600)loop++}return{won,ill,loop}},k);
 ok(!h.ill&&!h.loop,`${k}: hints are legal and never loop (hints alone win ${h.won}/40)`)};
const flow=async()=>{const p=await open(800,1280);await shot(p,'home-p');
 await p.click('#go');await p.waitForTimeout(300);await shot(p,'how');await p.click('#box .main');await still(p);await shot(p,'start-p');
 ok(await p.evaluate(()=>GS.G.cols.flat().length===54&&GS.G.stock.length===5),'54 cards dealt, five rows left');
 // tap a movable card
 const m=await p.evaluate(()=>{for(let f=0;f<10;f++){const t=GS.bestSpot(GS.G,f,1);if(t>=0)return[f,t]}});
 let q=await at(p,m[0],0);await p.touchscreen.tap(...q);await still(p);ok(await p.evaluate(()=>GS.G.undo.length)===1,'tap moves a card');
 await p.click('#undo');await still(p);ok(await p.evaluate(()=>GS.G.undo.length)===0,'undo');
 // drag the same card
 q=await at(p,m[0],0);const e=await at(p,m[1],0);await p.mouse.move(...q);await p.mouse.down();await p.mouse.move((q[0]+e[0])/2,q[1]+60,{steps:4});await shot(p,'drag');await p.mouse.move(e[0]+5,e[1]+40,{steps:4});await p.mouse.up();await still(p);
 ok(await p.evaluate(([f,t])=>{const u=GS.G.undo[0];return u&&u.f===f&&u.t===t},m),'drag moves a card');
 // drop on nothing: goes back
 const n0=await p.evaluate(()=>JSON.stringify(GS.G.cols));q=await at(p,m[1],0);await p.mouse.move(...q);await p.mouse.down();await p.mouse.move(q[0]+20,1000,{steps:4});await p.mouse.up();await still(p);
 ok(await p.evaluate(()=>JSON.stringify(GS.G.cols))===n0||await p.evaluate(()=>GS.G.undo.length)===2,'a stray drop is safe');
 await p.click('#hint');await p.waitForTimeout(60);await shot(p,'hint');
 await p.click('#deal');await still(p);ok(await p.evaluate(()=>GS.G.stock.length)===4,'deal a row');await shot(p,'dealt');
 const s=await p.evaluate(()=>JSON.stringify([GS.G.cols,GS.G.stock,GS.G.undo]));await p.reload();await p.waitForTimeout(300);ok((await p.textContent('#go')).startsWith('Continue deal 1'),'home offers to continue');await p.click('#go');
 ok(await p.evaluate(()=>JSON.stringify([GS.G.cols,GS.G.stock,GS.G.undo]))===s,'game survives a restart');
 // no dealing onto an empty column
 await p.evaluate(()=>{const g=GS.G;g.cols[0].push(...g.cols[3].splice(0));GS.measure()});await p.click('#deal');await p.waitForTimeout(250);ok(await p.evaluate(()=>GS.G.stock.length)===4&&(await p.textContent('#toast')).includes('empty column'),'explains why it will not deal');await shot(p,'toast');
 await p.click('#opt');ok(await p.isVisible('text=Restart this deal'),'menu');ok(await p.evaluate(()=>onBack())&&!await p.isVisible('#veil'),'back closes the menu');
 ok(await p.evaluate(()=>onBack())&&await p.isVisible('#home'),'back goes home');ok(await p.evaluate(()=>onBack())===false,'back leaves the app')};
// play a whole shipped deal by touch, at real speed for the finish
const whole=async(k,mode)=>{const p=await open(1280,800,{save:{seen:true,suits:k,sound:false}});let seed;await p.click(mode=='daily'?'#day':'#go');await still(p);
 const sol=fs.readFileSync(path.join(__dirname,`../web/spider/deals-${k}.txt`),'utf8').trim().split('\n');
 const hit=await p.evaluate(([k,sol])=>{const s=JSON.stringify(GS.G.cols);return sol.findIndex(l=>JSON.stringify(GS.freshDeal(+l.split(' ')[0],k).cols)===s)},[k,sol]);ok(hit>=0,`${mode} ${k}: deal is from the winnable list`);
 const m=sol[hit].split(' ').slice(1);let i=0,most=0;
 for(const x of m){i++;if(x=='D')await p.click('#deal');else{const[f,t,n]=x.split(',').map(Number);if(i%12==0||i>m.length-3){const a=await at(p,f,n-1),empty=await p.evaluate(t=>!GS.G.cols[t].length,t);
   const e=empty?null:await at(p,t,0);
   if(e){await p.mouse.move(...a);await p.mouse.down();await p.mouse.move(e[0],e[1]+6,{steps:3});await p.mouse.up()}else await p.evaluate(([f,t,n])=>{GS.doMove(GS.G,f,t,n);GS.measure()},[f,t,n])}
   else await p.evaluate(([f,t,n])=>{GS.doMove(GS.G,f,t,n);GS.measure();GS.status()},[f,t,n])}
  if(i%12==0||i>m.length-3||x=='D')await still(p);
  if(i===Math.round(m.length*.62))await shot(p,`mid-${mode}${k}`)}
 await p.waitForTimeout(500);await shot(p,`fly-${mode}${k}`);await p.waitForSelector('#veil:not([hidden])',{timeout:6000});await p.waitForTimeout(200);await shot(p,`win-${mode}${k}`);
 ok(await p.evaluate(m=>GS.S.won===1&&(m=='daily'?GS.S.streak===1:true),mode),`${mode} ${k}: win is counted`);await p.click('#box .main');ok(mode=='daily'||(await p.textContent('#ttl'))=='Deal 2',`${mode} ${k}: next deal`)};
// nothing leaves the safe area or the screen, at any size
const sizes=async()=>{for(const[n,w,h,sf,d]of[['pixel-p',427,952,[50,0,24,0],3],['pixel-l',952,427,[0,24,0,50],3],['fire-p',800,1280,[0,0,0,0],1.5],['fire-l',1280,800,[0,0,0,0],1.5],['small',360,640,[0,0,0,0],2]]){
 const p=await open(w,h,{d,save:{seen:true,suits:4,sound:false}});await p.evaluate(s=>setSafe(...s),sf);await p.waitForTimeout(150);
 const out=()=>p.evaluate(([t,r,b,l])=>{const o=[],W=innerWidth,H=innerHeight,t0=(n,q)=>{if(q.width&&(q.left<l-.5||q.top<t-.5||q.right>W-r+.5||q.bottom>H-b+.5))o.push(n+' '+[q.left,q.top,q.right,q.bottom].map(Math.round))};
  document.querySelectorAll('button,h1,#ttl,#left').forEach(e=>e.offsetParent&&t0(e.id||e.textContent,e.getBoundingClientRect()));
  document.querySelectorAll('button').forEach(e=>{if(e.offsetParent&&(e.scrollWidth>e.clientWidth+1||e.scrollHeight>e.clientHeight+2))o.push('text cut '+e.textContent)});
  if(GS.G)GS.spots().forEach((a,id)=>{const x=a[0]/GS.dpr,y=a[1]/GS.dpr;t0('card '+id,{left:x,top:y,right:x+GS.W*a[2]/GS.dpr,bottom:y+GS.H*a[2]/GS.dpr,width:1})});
  if(GS.G){const s=document.getElementById('stage').getBoundingClientRect();GS.G.cols.flat().forEach(c=>{const a=GS.spots().get(c[3]);if((a[1]+GS.H)/GS.dpr>s.bottom+1||(a[0]+GS.W)/GS.dpr>s.right+1)o.push('card off the table '+c[3])})}
  else{const m=document.querySelector('.menu').getBoundingClientRect();if(m.bottom>H-b)o.push('menu')}return o},sf);
 let e=await out();ok(!e.length,`${n}: home fits ${e.slice(0,3)}`);await shared.whole(p,ok,n,sf[2]);await shot(p,'home-'+n);
 await p.click('#go');await still(p);e=await out();ok(!e.length,`${n}: table fits ${e.slice(0,3)}`);await shot(p,'table-'+n);
 // the worst case: one very long column
 await p.evaluate(()=>{const g=GS.G,all=g.cols.flat();for(let d=0;d<4;d++)GS.doDeal(g);const c=g.cols;for(let i=1;i<4;i++)c[0].push(...c[i].splice(3));GS.measure()});e=await out();ok(!e.length,`${n}: a ${await p.evaluate(()=>GS.G.cols[0].length)}-card column fits ${e.slice(0,3)}`);await shot(p,'long-'+n);
 await p.click('#opt');await p.waitForTimeout(80);e=await p.evaluate(()=>{const b=document.getElementById('box');return b.scrollHeight-b.clientHeight});ok(e<=0||n.endsWith('l'),`${n}: menu fits`);await p.click('#box >> text=Settings');await p.waitForTimeout(80);await shot(p,'set-'+n)}};
const art=async()=>{const p=await open(1180,900);await p.evaluate(()=>{const c=document.createElement('canvas');c.width=1180;c.height=900;c.style='position:fixed;left:0;top:0;z-index:99;background:#0f6a4e';document.body.append(c);const g=c.getContext('2d');for(let s=0;s<4;s++)for(let r=1;r<=13;r++){const im=GS.makeCard(r,s,1,82,s==3&&r<4);g.drawImage(im,4+(r-1)*90,10+s*130)}g.drawImage(GS.makeCard(1,0,0,200),10,560);[[13,0],[12,1],[11,2]].forEach((k,i)=>g.drawImage(GS.makeCard(k[0],k[1],1,200),240+i*220,560));g.drawImage(GS.makeCard(10,3,1,200),900,560)});await shot(p,'cards')};
const brown=async()=>{const p=await open(1280,800,{d:1.5});await shared.brown(p,ok,n=>shot(p,n))};
await Promise.all([brown(),deals(1),deals(2),deals(4),flow(),whole(1,'level'),whole(4,'level'),whole(2,'daily'),sizes(),art()].map(q=>q.catch(e=>ok(false,'crashed: '+e.message.slice(0,300)))));
await b.close();console.log(bad?bad+' FAILED':'all passed');process.exit(bad?1:0)})();

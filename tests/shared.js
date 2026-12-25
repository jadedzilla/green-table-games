// Serves a game's page locally: Chromium sometimes loses localStorage on reload for pages opened from a file
module.exports.serve=game=>new Promise(done=>{const page=require('fs').readFileSync(require('path').join(__dirname,'../web/out',game+'.html'));
 const s=require('http').createServer((q,r)=>{r.setHeader('content-type','text/html; charset=utf-8');r.end(page)}).listen(0,'127.0.0.1',()=>done('http://127.0.0.1:'+s.address().port+'/'))});
// The brown table can be chosen in Settings, is a plain fade like the greens, and is remembered
module.exports.brown=async(p,ok,shot)=>{await p.click('#set');await p.click('#box >> text="Brown"');await p.waitForTimeout(100);await shot('brown-settings');await p.click('text=Done');
 const look=()=>p.evaluate(()=>{const b=getComputedStyle(document.getElementById('home')).backgroundImage;return[document.documentElement.dataset.look,b.startsWith('radial-gradient(')&&!b.includes('url')]+''});
 ok(await look()=='brown,true','brown can be chosen');await shot('brown-home');await p.reload();await p.waitForTimeout(300);ok(await look()=='brown,true','brown is remembered');
 await p.evaluate(()=>{const k=Object.keys(localStorage)[0],s=JSON.parse(localStorage[k]);s.look='leather';localStorage[k]=JSON.stringify(s)});await p.reload();await p.waitForTimeout(300);ok(await look()=='brown,true','the old leather setting becomes brown');
 await p.click('#go');await p.waitForTimeout(500);if(await p.isVisible('text=Got it'))await p.click('text=Got it');await p.waitForTimeout(2500);await shot('brown-play')};
// The row of sample pieces under the logo must not be cut off (phones leave it out)
module.exports.whole=async(p,ok,tag)=>{await p.waitForTimeout(150);const n=await p.evaluate(()=>{const c=document.getElementById('fan');if(!c.clientWidth)return 0;const d=c.getContext('2d').getImageData(0,c.height-1,c.width,1).data;let n=0;for(let i=3;i<d.length;i+=4)if(d[i])n++;return n});ok(!n,'sample pieces whole '+tag+' '+n)};

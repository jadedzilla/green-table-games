/* ===== shared: buttons, back key, screen changes and start-up =====
   The game's file provides: S, SWITCHES, THING, start, measure, draw, status, home, fan, undo, hint, howTo, extras */
$('go').onclick=()=>{start('level');if(!S.seen){S.seen=true;save();howTo()}};
$('day').onclick=()=>start('daily');$('how').onclick=howTo;$('set').onclick=settings;
$('back').onclick=goHome;$('undo').onclick=undo;$('hint').onclick=hint;
$('opt').onclick=()=>dialog('Paused','',[['Keep playing',null,1],['Restart this '+THING,()=>start(G.mode,true)],...extras(),['Settings',settings],['How to play',howTo]]);
$('veil').onclick=e=>{if(e.target===$('veil')&&!locked)closeBox()};
window.onBack=()=>{if(!$('veil').hidden){if(!locked){closeBox();return true}closeBox();goHome();return true}if(G){goHome();return true}return false};
document.addEventListener('keydown',e=>{if(e.key==='Escape'&&!$('veil').hidden&&!locked)closeBox();if(G&&$('veil').hidden&&(e.ctrlKey||e.metaKey)&&e.key==='z'){e.preventDefault();undo()}});
let rt;window.addEventListener('resize',()=>{clearTimeout(rt);rt=setTimeout(()=>G?measure():home(),60)});
window.setSafe=(t,r,b,l)=>{const e=document.documentElement.style;e.setProperty('--nt',t+'px');e.setProperty('--nr',r+'px');e.setProperty('--nb',b+'px');e.setProperty('--nl',l+'px');G?measure():home()};
if(window.Native&&Native.safe){const v=Native.safe().split(',').map(Number);if(v.length==4)setTimeout(()=>setSafe(...v))}
if(S.look==='leather')S.look='brown'; // its name in Mahjong 1.18 and Spider 1.6
if(S.look==='light'||S.look==='dark')S.look='green'; // offered up to 1.0.4
refresh();
if(document.fonts&&document.fonts.load)Promise.all([document.fonts.load('700 20px Atk'),document.fonts.load('400 20px Atk')]).then(refresh,()=>{});

/* Mockup logic for lists-and-polish. Data: ../../home/assets/data.js. Query: ?v=mylist|later|home|detail&state=... */
(function(){
const $=s=>document.querySelector(s);
const qs=new URLSearchParams(location.search);
const v=qs.get('v')||'mylist', st=qs.get('state')||'tv';
const kind=st.includes('movies')?'movies':'tv';
const D=TVG_DATA[kind];
const page=document.body.dataset.page;
const PAL=['#5b3df5','#e0457b','#1fa37a','#e8742c','#2a8bd6','#9a46c9','#c9a227','#2f6f8f'];
const grad=t=>{let h=0;for(const c of t)h=(h*31+c.charCodeAt(0))%8;return `linear-gradient(160deg,${PAL[h]},#10131c)`;};
const esc=s=>String(s).replace(/&/g,'&amp;').replace(/</g,'&lt;');
const by=n=>D.find(t=>t.t===n)||D[0];
const ICON={
 home:'<svg viewBox="0 0 24 24"><path d="M3 11l9-8 9 8v9a1 1 0 0 1-1 1h-5v-6H9v6H4a1 1 0 0 1-1-1z"/></svg>',
 liked:'<svg viewBox="0 0 24 24"><path d="M2 10h4v11H2zM6 10l4-8c2 0 3 1 3 3l-1 4h7a2 2 0 0 1 2 2l-2 7a2 2 0 0 1-2 1H6"/></svg>',
 later:'<svg viewBox="0 0 24 24"><path d="M6 3h12a1 1 0 0 1 1 1v17l-7-4-7 4V4a1 1 0 0 1 1-1z"/></svg>'};
const link=(vv,s)=>`${page}.html?v=${vv}&state=${s}`;
const imgTag=t=>`<img src="${t.img}" alt="" loading="lazy" referrerpolicy="no-referrer" onerror="this.parentNode.classList.add('noimg');this.remove()">`;

function nav(){
 const mk=(id,icon,label)=>`<a class="nav-item ${v===id?'active':''}" href="${link(id,kind)}"><span class="ic">${ICON[icon]}</span>${label}</a>`;
 const html=mk('home','home','Home')+mk('mylist','liked','Liked')+mk('later','later','Watch later');
 document.querySelectorAll('.app-nav,.bottom-nav').forEach(n=>n.innerHTML=html);
}
/* TV Shows / Movies toggle: keeps the current page, switches section */
function seg(){
 return `<div class="seg" data-v="${kind}"><span class="thumb"></span><button class="${kind==='tv'?'on':''}" onclick="location.href='${link(v,'tv')}'">TV Shows</button><button class="${kind==='movies'?'on':''}" onclick="location.href='${link(v,'movies')}'">Movies</button></div>`;
}
function ep(i){const k=i%3;return k===0?['new','New episode: Season 2, Episode 4']:k===1?['soon','Coming soon: Sat 14 Nov - Season 3, Episode 7']:['none','No new or upcoming episodes known'];}
function item(t,i,type){
 const e=kind==='tv'?ep(i):null;
 const btn=type==='liked'?`<button class="act" aria-label="Remove from Liked" title="Remove from Liked">${ICON.liked}</button>`:`<button class="act later" aria-label="Remove from Watch later" title="Remove from Watch later">${ICON.later}</button>`;
 const meta=(kind==='tv'?t.svc+' · ':'')+t.g[0]+' · '+t.yr;
 return `<div class="li"><div class="poster" style="--g:${grad(t.t)}">${imgTag(t)}<span class="pt">${esc(t.t)}</span></div><div class="li-body"><h4>${esc(t.t)}</h4><div class="li-meta">${meta}</div>${e?`<div class="li-ep ${e[0]}"><i></i>${e[1]}</div>`:`<div class="li-ep ${i%2?'new':'none'}"><i></i>${i%2?'New release: 29 Oct 2026':'Released '+t.yr}</div>`}</div>${btn}</div>`;
}
function listPage(type){
 const liked=type==='liked';
 const word=kind==='tv'?'TV shows':'movies';
 let items=st.startsWith('empty')?[]:D.slice(liked?0:4,liked?7:10);
 let body;
 if(!items.length){
  body=liked
   ?`<div class="empty-state"><div class="big">${ICON.liked}</div><h3>No liked ${word} yet</h3><p>Tap the thumbs up on any title and it appears here.${kind==='tv'?' Liked shows also tell you when a new episode drops.':' Liked movies help us suggest more you will enjoy.'}</p><a class="btn primary" href="${link('home',kind)}">Browse ${word}</a></div>`
   :`<div class="empty-state"><div class="big later">${ICON.later}</div><h3>Nothing to watch later</h3><p>Open any title and tap Watch later to keep it here for when you have time. It does not change what we suggest.</p><a class="btn primary" href="${link('home',kind)}">Browse ${word}</a></div>`;
  if(st==='empty-other')body+=`<p class="hint" style="text-align:center">Mockup note: empty for this section only; the other section still has titles. Each section has its own empty state.</p>`;
 }else body=`<div class="list-grid">${items.map((t,i)=>item(t,i,type)).join('')}</div>`;
 return `<header class="page-head"><h1>${liked?'Liked':'Watch later'}<small>${liked?'Titles you liked':'Titles to watch later'} · ${kind==='tv'?'TV Shows':'Movies'}${items.length?' · '+items.length:''}</small></h1>${seg()}</header>${body}`;
}
/* ---- Because you liked: one row per liked title (up to 3 most recent), each candidate only in its best-matching row ---- */
function becauseRows(){
 const long=st.includes('long');
 const LONG='The Lord of the Rings: The Rings of Power - Extended Cut of the Complete First Season';
 let likes=(kind==='tv'?['Stranger Things','The Mandalorian','Slow Horses']:['Beetlejuice','Hocus Pocus','Ghostbusters']).map(by);
 likes=likes.map((t,i)=>({...t,name:long&&i===0?LONG:t.t}));
 if(st.includes('hidden'))likes[2]={t:'Chernobyl',name:'Chernobyl',g:['Documentary','War','History']};
 const disliked=new Set([D[10].t]);
 const likedNames=new Set(likes.map(l=>l.t));
 const best=new Map();
 D.forEach(c=>{
  if(likedNames.has(c.t)||disliked.has(c.t))return;
  likes.forEach((l,i)=>{
   const n=c.g.filter(g=>l.g.includes(g)).length, b=best.get(c);
   if(n>0&&(!b||n>b.n))best.set(c,{i,n}); // strict ">" : a tie keeps the more recent like
  });
 });
 const rows=likes.map((l,i)=>({l,items:[...best].filter(([c,b])=>b.i===i).sort((a,b)=>b[1].n-a[1].n).map(([c])=>c)})).filter(r=>r.items.length);
 const cards=r=>r.items.slice(0,12).map(t=>`<div class="card"><div class="poster" style="--g:${grad(t.t)}">${imgTag(t)}<span class="pt">${esc(t.t)}</span><button class="heart" aria-label="Like">${ICON.liked}</button></div><div class="cap">${esc(t.t)}<span class="why">${t.g.filter(g=>r.l.g.includes(g)).slice(0,2).join(', ')}</span></div></div>`).join('');
 const hiddenNote=rows.length<3?`<p class="hint">Mockup note: ${3-rows.length} liked title(s) found no matching titles, so no row is shown for them (no empty row, no placeholder).</p>`:'';
 return `<header class="page-head"><h1 style="font-size:20px">TV<b style="color:var(--accent)">Guide</b></h1>${seg()}</header>
 <div class="sec-title">Suggested rows (replace the single "Suggested for you" row)</div>
 ${rows.map(r=>`<section class="row"><div class="row-head"><div><h3 class="because"><span class="pre">Because you liked </span><span class="ttl" title="${esc(r.l.name)}">${esc(r.l.name)}</span></h3><small>${r.items.length} similar ${kind==='tv'?'shows':'movies'}</small></div><button class="more">See all</button></div><div class="track">${cards(r)}</div></section>`).join('')}
 ${hiddenNote}`;
}
/* ---- detail excerpt ---- */
function detail(){
 const t=kind==='movies'?by('Beetlejuice'):by('Slow Horses');
 const unknown=st.includes('unknown'), isNew=st.includes('new');
 const wc=unknown
  ?`<div class="wcard unknown"><div class="wlogo">?</div><div><b>Unknown service</b></div></div>`
  :`<div class="wcard"><div class="wlogo">${t.svc[0]}</div><div><b>${t.svc}</b><small>Streaming service</small></div></div>`;
 const tiles=kind==='tv'
  ?`<div class="eptiles"><div class="etile ${isNew?'newer':''}"><div class="kicker">Last aired ${isNew?'<span class="tag-new">NEW</span>':'<span class="tag-recent">RECENT</span>'}</div><b>Season 5, Episode 3</b><div class="d">Dead Man's Hand · <span class="date">${isNew?'3 Nov 2026':'12 Mar 2026'}</span></div></div><div class="etile soon"><div class="kicker">Coming soon</div><b>Season 5, Episode 4</b><div class="d">Ghost Town · <span class="date">Sat 14 Nov 2026</span></div></div></div>`
  :`<div class="eptiles one"><div class="etile"><div class="kicker">Release</div><b>Released 30 Mar 1988</b></div></div>`;
 return `<div class="dx-wrap"><div class="dx-bar"><button class="back" aria-label="Back">&larr;</button></div>
 <div class="dx-hero"><div class="dx-poster" style="--g:${grad(t.t)}">${imgTag(t)}</div><div class="dx-info"><div class="kicker">${kind==='tv'?'TV show':'Movie'}</div><h1>${esc(t.t)}</h1><div class="meta"><span>${t.yr}</span>${unknown?'':`<span class="pill">${t.svc}</span>`}</div></div></div>
 <section class="sec"><h3>Where to watch</h3>${wc}${tiles}</section>
 <p class="hint">Mockup note: excerpt of the detail screen (rest unchanged). Last aired = "d MMM yyyy"; Coming soon = "EEE d MMM yyyy" (consistency, flagged).</p></div>`;
}
function render(){
 nav();
 let h;
 if(v==='mylist')h=listPage('liked');
 else if(v==='later')h=listPage('later');
 else if(v==='home')h=becauseRows();
 else{h=detail();document.querySelectorAll('.bottom-nav,.app-nav').forEach(n=>n.style.display='none');}
 $('#view').innerHTML=h;
 document.querySelectorAll('.li .act').forEach(b=>b.addEventListener('click',()=>{
  const li=b.closest('.li');li.classList.add('leaving');setTimeout(()=>li.remove(),280);
  $('#toastmsg').textContent=v==='later'?'Removed from Watch later':'Removed from Liked';$('#undo').hidden=false;
  const t=$('#toast');t.classList.add('show');setTimeout(()=>t.classList.remove('show'),3000);
 }));
}
function fit(){const d=$('.device'),s=$('.stage');const k=Math.min(1,(s.clientWidth-32)/d.offsetWidth);d.style.transform=`scale(${k})`;d.style.marginRight=-(d.offsetWidth*(1-k))+'px';d.style.marginBottom=-(d.offsetHeight*(1-k))+'px';}
window.addEventListener('DOMContentLoaded',()=>{
 render();fit();
 document.querySelectorAll('.viewer-bar [data-st]').forEach(a=>{const [vv,s]=a.dataset.st.split(':');a.href=link(vv,s);if(vv===v&&s===st)a.classList.add('cur');});
});
window.addEventListener('resize',fit);
})();

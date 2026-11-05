/* TV Guide - Home mockup behaviour. Demo only; data comes from data.js (real TVmaze/Cinemeta titles + posters). */
(function(){
const SERVICES=['Netflix','HBO','Apple TV+','Prime Video','Disney+','Hulu'];
const GENRES=['Drama','Comedy','Action','Thriller','Sci-Fi','Fantasy','Crime','Horror','Mystery','Adventure'];
const FAV0={tv:['Severance','The Last of Us','Silo','Andor','The Bear','Ted Lasso'],movies:['Project Hail Mary','Coraline','Beetlejuice','Weapons']};
const NEW0={Severance:'S3 E4',Silo:'S3 E6','The Bear':'S5 E2',Andor:'S3 E1'};   // aired 7 days ago or less
const RECENT0={'Ted Lasso':'S3 E12','The Last of Us':'S2 E7'};                // aired 8-30 days ago
const PAL=['#6d3df0','#e0457b','#1fa2c9','#f08a2e','#2bb673','#c0392b','#5b6ee1','#9b59b6'];
const grad=t=>{let h=0;for(const c of t)h=(h*31+c.charCodeAt(0))%8;return `linear-gradient(160deg,${PAL[h]},#10131c)`;};
const $=(s,r=document)=>r.querySelector(s);
const esc=s=>String(s).replace(/&/g,'&amp;').replace(/</g,'&lt;');

const S={kind:'tv',svc:new Set(),genre:new Set(),q:'',screen:'home',list:'top',prev:'home',filtersOpen:false,favs:{tv:new Set(),movies:new Set()},nav:'home'};
try{const p=JSON.parse(localStorage.getItem('tvg-mock2')||'{}');if(p.kind)S.kind=p.kind;S.svc=new Set(p.svc||[]);S.genre=new Set(p.genre||[]);}catch(e){}
const save=()=>localStorage.setItem('tvg-mock2',JSON.stringify({kind:S.kind,svc:[...S.svc],genre:[...S.genre]}));
for(const k of ['tv','movies'])for(const t of TVG_DATA[k])if(FAV0[k].includes(t.t))S.favs[k].add(t.id);

const items=()=>TVG_DATA[S.kind];
const byId=id=>items().find(t=>t.id===id);
const kindWord=()=>S.kind==='tv'?'shows':'movies';
const useSvc=()=>S.kind==='tv';   // Movies: genre filters only
const passFilters=t=>(!useSvc()||!S.svc.size||S.svc.has(t.svc))&&(!S.genre.size||t.g.some(g=>S.genre.has(g)));
const isFav=t=>S.favs[S.kind].has(t.id);
const full=s=>s.replace(/S(\d+) E(\d+)/,'Season $1, Episode $2');
const UPCOMING={Silo:['Fri 14 Nov','S3 E7'],'The Last of Us':['Sun 16 Nov','S3 E1'],Andor:['Thu 20 Nov','S3 E2'],'Ted Lasso':['Wed 26 Nov','S4 E1']};
const upcoming=t=>S.kind==='tv'&&isFav(t)&&UPCOMING[t.t]?'Coming soon: '+UPCOMING[t.t][0]+' \u2013 '+full(UPCOMING[t.t][1]):null;
const newEp=t=>S.kind==='tv'&&isFav(t)?NEW0[t.t]:null;
const recentEp=t=>S.kind==='tv'&&isFav(t)&&!NEW0[t.t]?RECENT0[t.t]:null;

// ---- list builders (Favourites ignores filters; hero, Suggested, Top obey them) ----
const favourites=()=>items().filter(isFav);
const suggested=()=>{const f=favourites();return items().filter(t=>!isFav(t)&&passFilters(t)).map(t=>({t,s:f.find(x=>x.g.some(g=>t.g.includes(g)))})).filter(x=>x.s).map(x=>({...x.t,why:'Because you like '+x.s.t}));};
const top=()=>items().filter(passFilters);   // data.js is already sorted by rating
const heroList=()=>{const a=favourites().filter(t=>newEp(t)&&passFilters(t));for(const t of top()){if(a.length>=3)break;if(!a.includes(t))a.push(t);}return a.slice(0,3);};
const LISTS={fav:{title:()=>'Favourites',sub:()=>'Your saved '+kindWord(),get:favourites},sugg:{title:()=>'Suggested for you',sub:()=>'Based on your favourites',get:suggested},top:{title:()=>'Top '+kindWord(),sub:()=>'Most popular right now',get:top}};

// ---- rendering ----
function card(t,why){
  const n=newEp(t);
  return `<div class="card" data-id="${t.id}"><div class="poster" style="--g:${grad(t.t)}"><img src="${t.img}" alt="" loading="lazy" referrerpolicy="no-referrer" onerror="this.parentNode.classList.add('noimg');this.remove()"><span class="pt">${esc(t.t)}</span>${n?`<span class="badge-new">NEW ${n}</span>`:recentEp(t)?`<span class="badge-new recent">RECENT ${recentEp(t)}</span>`:''}<button class="heart ${isFav(t)?'on':''}" data-heart="${t.id}" aria-label="Favourite" title="Favourite">&#9829;</button></div><div class="cap">${esc(t.t)}<span class="${why?'why':''}">${esc(why||t.svc+' · '+t.g[0])}</span></div></div>`;
}
const row=(key,list)=>`<section class="row"><div class="row-head"><h3>${LISTS[key].title()}<small>${LISTS[key].sub()}</small></h3><button class="more" data-all="${key}">See all</button></div>${list.length?`<div class="track">${list.slice(0,12).map(t=>card(t,t.why)).join('')}</div>`:`<div class="empty">${key==='fav'?'Tap the heart on any title to add it here.':'No '+kindWord()+' match your filters.'}</div>`}</section>`;

function heroHtml(){
  const hs=heroList();if(!hs.length)return '';
  return `<div class="hero" id="hero">${hs.map((t,i)=>{const n=newEp(t);return `<div class="slide ${i?'':'on'}" data-id="${t.id}" style="--g:${grad(t.t)}"><div class="bg" style="background-image:url('${t.img}')"></div><div class="hero-poster"><img src="${t.img}" alt="" referrerpolicy="no-referrer" onerror="this.remove()"></div><div class="hero-text"><div class="kicker">${n?'New episode '+n+' · '+t.svc:'Trending on '+t.svc}</div><h2>${esc(t.t)}</h2><div class="meta"><span class="pill">${t.g[0]}</span><span>${t.yr}</span>${t.rt?`<span>&#9733; ${t.rt}</span>`:''}</div><button class="btn fav-btn ${isFav(t)?'on':''}" data-heart="${t.id}">&#9829; <span>${isFav(t)?'In Favourites':'Favourite'}</span></button></div></div>`;}).join('')}<div class="dots">${hs.map((_,i)=>`<i class="${i?'':'on'}"></i>`).join('')}</div></div>`;
}

function renderHome(){
  let h;
  if(S.q){
    const r=items().filter(t=>t.t.toLowerCase().includes(S.q.toLowerCase())&&passFilters(t));
    h=`<section class="row"><div class="row-head"><h3>Results for "${esc(S.q)}"<small>${r.length} ${kindWord()} found</small></h3></div>${r.length?`<div class="grid">${r.map(t=>card(t)).join('')}</div>`:'<div class="empty">Nothing found. Try another title or clear the filters.</div>'}</section>`;
  }else{
    h=heroHtml()+row('fav',favourites())+row('sugg',suggested())+row('top',top());
  }
  $('#content').innerHTML=h;
  $('.seg').dataset.v=S.kind;
  document.querySelectorAll('.seg button').forEach(b=>b.classList.toggle('on',b.dataset.v===S.kind));
  const n=(useSvc()?S.svc.size:0)+S.genre.size,fb=$('#fbadge');fb.hidden=!n;fb.textContent=n;
  document.querySelectorAll('.filters .chip').forEach(c=>c.classList.toggle('on',(c.dataset.s?S.svc:S.genre).has(c.dataset.s||c.dataset.g)));
  $('#q').nextElementSibling.hidden=!S.q;
  $('#svcGroup').hidden=!useSvc();
  startHero();
}
function listItem(t){
  const n=newEp(t),r=recentEp(t),u=upcoming(t);
  return `<div class="li" data-id="${t.id}"><div class="poster" style="--g:${grad(t.t)}"><img src="${t.img}" alt="" loading="lazy" referrerpolicy="no-referrer" onerror="this.parentNode.classList.add('noimg');this.remove()"><span class="pt">${esc(t.t)}</span></div><div class="li-body"><h4>${esc(t.t)}</h4><div class="li-meta">${t.svc} \u00b7 ${t.g.slice(0,2).join(', ')} \u00b7 ${t.yr}</div>${n?`<div class="li-ep new"><i></i>New episode: ${full(n)}</div>`:''}${r?`<div class="li-ep recent"><i></i>Recent episode: ${full(r)}</div>`:''}${u?`<div class="li-ep soon"><i></i>${u}</div>`:''}${!n&&!r&&!u?'<div class="li-ep none">No new or upcoming episodes known</div>':''}</div><button class="heart on" data-heart="${t.id}" aria-label="Remove from Favourites">&#9829;</button></div>`;
}
function renderSeeAll(){
  const L=LISTS[S.list],list=L.get(),filt=[...(useSvc()?S.svc:[]),...S.genre];
  if(S.list==='fav'){
    $('#seeScreen').innerHTML=`<div class="screen-bar"><button class="icon-btn" data-back aria-label="Back">&larr;</button><h2>My List<small>${list.length} ${kindWord()} \u00b7 filters not applied</small></h2></div>${list.length?`<div class="list-grid">${list.map(listItem).join('')}</div>`:'<div class="empty">Tap the heart on any title to add it here.</div>'}`;
    return;
  }
  $('#seeScreen').innerHTML=`<div class="screen-bar"><button class="icon-btn" data-back aria-label="Back">&larr;</button><h2>${L.title()}<small>${list.length} ${kindWord()}</small></h2></div>
  <div class="sub-chips">${S.list==='fav'?'<span>Favourites ignore filters</span>':filt.length?'<span>Filtered by</span>'+filt.map(f=>`<span class="pill">${f}</span>`).join(''):'<span>No filters applied</span>'}</div>
  ${list.length?`<div class="grid">${list.map(t=>card(t,t.why)).join('')}</div>`:'<div class="empty">Nothing here yet.</div>'}`;
}
function show(screen){
  const main=$('.main');
  if(S.screen==='home')S.homeY=main.scrollTop;
  S.screen=screen;
  $('#homeScreen').hidden=screen!=='home';$('#seeScreen').hidden=screen!=='see';
  if(screen==='see')renderSeeAll();
  S.nav=(screen==='see'&&S.list==='fav'&&S.fromNav)?'list':'home';
  syncNav();
  main.scrollTop=screen==='home'?(S.homeY||0):0;
}
const syncNav=()=>document.querySelectorAll('[data-nav]').forEach(b=>b.classList.toggle('active',b.dataset.nav===S.nav));
function refresh(){
  const main=$('.main'),y=main.scrollTop;
  const xs=[...document.querySelectorAll('.track')].map(t=>t.scrollLeft);
  if(S.screen==='home')renderHome();else if(S.screen==='see')renderSeeAll();
  main.scrollTop=y;document.querySelectorAll('.track').forEach((t,i)=>t.scrollLeft=xs[i]||0);
}

let heroTimer;
function startHero(){
  clearInterval(heroTimer);const h=$('#hero');if(!h)return;
  const sl=[...h.querySelectorAll('.slide')],dt=[...h.querySelectorAll('.dots i')];let i=0;
  heroTimer=setInterval(()=>{if(!document.contains(h))return;sl[i].classList.remove('on');dt[i].classList.remove('on');i=(i+1)%sl.length;sl[i].classList.add('on');dt[i].classList.add('on');},5000);
}
let undo=null;
function toast(msg,undoFn){
  const t=$('#toast');$('#toastmsg').textContent=msg;undo=undoFn||null;$('#undo').hidden=!undoFn;
  t.classList.add('show');clearTimeout(toast.t);toast.t=setTimeout(()=>t.classList.remove('show'),3000);
}
function setFav(id,on,silent){
  const set=S.favs[S.kind];on?set.add(id):set.delete(id);
  const t=byId(id);
  if(!silent)toast((on?'Added to Favourites: ':'Removed from Favourites: ')+t.t,()=>{setFav(id,!on,true);toast('Undone');});
  // update every heart for this title without rebuilding scroll positions
  document.querySelectorAll(`[data-heart="${id}"]`).forEach(b=>{b.classList.toggle('on',on);const s=b.querySelector('span');if(s)s.textContent=on?'In Favourites':'Favourite';});
  clearTimeout(setFav.t);setFav.t=setTimeout(refresh,silent?0:650);   // let the pop animation finish, then re-sort rows
}

const scanned=new Set();   // sections already scanned this session (stands in for the 24h rule)
function enterKind(){
  if(S.offline||scanned.has(S.kind))return;
  scanned.add(S.kind);scan(false);
}
function applyOffline(){
  $('#offline').hidden=!S.offline;
  const b=$('#offtoggle');if(b)b.textContent=S.offline?'Back on Wi-Fi':'Simulate mobile data';
}
function build(){
  $('.main').addEventListener('scroll',e=>{$('#totop').classList.toggle('show',e.target.scrollTop>700);});
  $('#totop').addEventListener('click',()=>{$('.main').scrollTop=0;});
  // mouse drag-to-scroll on carousels (touch swipe works natively)
  let drag=null;
  document.addEventListener('mousedown',e=>{const t=e.target.closest('.track');if(t)drag={t,x:e.clientX,l:t.scrollLeft,m:false};});
  document.addEventListener('mousemove',e=>{if(!drag)return;const dx=e.clientX-drag.x;if(Math.abs(dx)>5)drag.m=true;if(drag.m)drag.t.scrollLeft=drag.l-dx;});
  document.addEventListener('mouseup',()=>{if(drag&&drag.m)S.noClick=true;drag=null;setTimeout(()=>{S.noClick=false;},0);});
  document.addEventListener('click',e=>{if(S.noClick){e.stopPropagation();e.preventDefault();}},true);
  $('#filters').innerHTML=`<div><div class="filter-card"><div id="svcGroup"><h4>Network / service</h4><div class="chips">${SERVICES.map(s=>`<button class="chip" data-s="${s}">${s}</button>`).join('')}</div></div><div><h4>Genre</h4><div class="chips">${GENRES.map(s=>`<button class="chip" data-g="${s}">${s}</button>`).join('')}</div></div><button class="btn-block" id="clear">Clear all filters</button></div></div>`;
  document.addEventListener('click',e=>{
    const t=e.target.closest('button,.card,.slide,.chip');if(!t)return;
    const d=t.dataset;
    if(d.v){S.kind=d.v;save();S.q='';$('#q').value='';refresh();enterKind();return;}
    if(t.id==='offtoggle'){S.offline=!S.offline;applyOffline();return;}
    if(t.id==='ftoggle'){S.filtersOpen=!S.filtersOpen;$('#filters').classList.toggle('open',S.filtersOpen);t.classList.toggle('on',S.filtersOpen);return;}
    if(t.id==='clear'){S.svc.clear();S.genre.clear();save();refresh();return;}
    if(d.s){tog(S.svc,d.s);return;}
    if(d.g){tog(S.genre,d.g);return;}
    if(d.heart!==undefined){e.stopPropagation();setFav(d.heart,!S.favs[S.kind].has(d.heart));return;}
    if(d.all){S.list=d.all;S.fromNav=false;show('see');return;}
    if(d.back!==undefined){show('home');return;}
    if(d.nav){
      if(d.nav==='home'){S.q='';$('#q').value='';show('home');refresh();$('.main').scrollTop=0;}
      if(d.nav==='list'){S.list='fav';S.fromNav=true;show('see');}
      return;
    }
    if(d.switch!==undefined){t.classList.toggle('on');return;}
    if(t.id==='undo'){undo&&undo();return;}
    if(t.id==='qx'){S.q='';$('#q').value='';refresh();return;}
    const c=t.closest('.card,.slide');
    if(c&&c.dataset.id){toast('Title details open here (designed in a later feature)');}
  });
  $('#q').addEventListener('input',e=>{S.q=e.target.value.trim();refresh();});
}
function tog(set,v){set.has(v)?set.delete(v):set.add(v);save();refresh();}

// scan-on-open: skeleton + status pill, then reveal
function scan(hold){
  const c=$('#scanwrap'),bar=$('#scanbar');c.className='loading';bar.hidden=false;
  const steps=useSvc()?SERVICES.filter(s=>!S.svc.size||S.svc.has(s)):['movie catalogue'];
  let i=0;const lab=$('#scanlab'),fill=$('#scanfill');
  const tick=()=>{
    lab.textContent='Scanning '+steps[Math.min(i,steps.length-1)]+(S.genre.size?' · '+[...S.genre].join(', '):'')+'…';
    fill.style.width=Math.min(100,(i+1)/steps.length*100)+'%';i++;
    if(hold){if(i>=steps.length)i=steps.length-1;setTimeout(tick,500);return;}
    if(i<steps.length){setTimeout(tick,450);return;}
    setTimeout(()=>{c.className='ready';bar.hidden=true;toast('Up to date');},450);
  };
  tick();
}

function fit(){
  const d=$('.device'),st=$('.stage');if(!d)return;
  const s=Math.min(1,(st.clientWidth-32)/d.offsetWidth);
  d.style.transform=`scale(${s})`;
  d.style.marginRight=-(d.offsetWidth*(1-s))+'px';d.style.marginBottom=-(d.offsetHeight*(1-s))+'px';
}
window.addEventListener('DOMContentLoaded',()=>{
  build();renderHome();syncNav();
  const qs=new URLSearchParams(location.search);S.offline=qs.get('state')==='offline';applyOffline();
  scanned.add(S.kind);
  if(S.offline){$('#scanwrap').className='ready';$('#scanbar').hidden=true;}else scan(qs.get('state')==='loading');
  const r=$('#replay');r&&r.addEventListener('click',()=>{show('home');S.offline=false;applyOffline();scan(false);});
  fit();
});
window.addEventListener('resize',fit);
})();

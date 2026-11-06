/* TV Guide - Title detail + My List mockup logic. Demo data only (TVG_DATA from ../home/assets/data.js). */
(function(){
const Q=new URLSearchParams(location.search);
const view=Q.get('v')||'detail';
const state=Q.get('state')||(view==='mylist'?'fav-tv':'full');
const dev=document.querySelector('.device');
const main=document.getElementById('view');
const toastEl=document.getElementById('toast'),toastMsg=document.getElementById('toastmsg'),undoBtn=document.getElementById('undo');
const FILE=location.pathname.split('/').pop();
const DAY=86400000, NOW=new Date();
const all=[...TVG_DATA.tv.map(x=>({...x,type:'tv'})),...TVG_DATA.movies.map(x=>({...x,type:'movie'}))];
const byId=Object.fromEntries(all.map(x=>[x.id,x]));

/* ---------- helpers ---------- */
const hash=s=>[...s].reduce((a,c)=>(a*31+c.charCodeAt(0))>>>0,7);
const grad=t=>{const h=hash(t)%360;return `linear-gradient(160deg,hsl(${h} 55% 38%),hsl(${(h+40)%360} 60% 16%))`};
const esc=s=>String(s).replace(/[&<>"]/g,c=>({'&':'&amp;','<':'&lt;','>':'&gt;','"':'&quot;'}[c]));
const at=o=>new Date(NOW.getTime()+o*DAY);
const fmtDay=d=>d.toLocaleDateString('en-GB',{weekday:'short',day:'numeric',month:'short'}).replace(',','');
const daysAgo=d=>Math.floor((NOW-d)/DAY);
const runtimeTxt=m=>m>=60?`${Math.floor(m/60)}h ${m%60?m%60+'m':''}`.trim():`${m} min`;
const BOOKMARK=(f)=>`<svg viewBox="0 0 24 24" fill="${f?'currentColor':'none'}" stroke="currentColor" stroke-width="2" stroke-linejoin="round" aria-hidden="true"><path d="M6 3h12v18l-6-4.5L6 21z"/></svg>`;
const SVC={Netflix:['#E50914','N'],HBO:['#5B2AD0','H'],'Apple TV+':['#2B2F3A','A'],'Prime Video':['#00A8E1','P'],'Disney+':['#113CCF','D'],Hulu:['#1CE783','h']};
const OV=[
 'A group of strangers is pulled into a mystery that reaches far beyond the town they thought they knew. As old secrets surface, loyalties are tested and no one is quite who they seem. Part thriller, part character study, it slowly peels back one layer at a time and rewards close attention right through to the final scene.',
 'When an ordinary routine is turned upside down, two unlikely allies have to work together to put things right. Funny, warm and sharp in equal measure, with a cast that makes every scene feel lived in. Short enough to binge, good enough to rewatch.',
 'Years after the events that changed everything, the survivors face a choice that could undo what they have built. Big ideas, big set pieces and a story that keeps raising the stakes without losing its heart.'
];
function load(k,def){try{const v=JSON.parse(localStorage.getItem(k));return Array.isArray(v)?v:def}catch(e){return def}}
let fav=load('tvd-fav',['tv44933','tv2993','tv17861','tv46562','tv5','tt0107120','tt0327597','tt37287335']);
let later=load('tvd-later',['tv38052','tv44778','tv45039','tv43687','tt12042730','tt0077651']);
const save=()=>{localStorage.setItem('tvd-fav',JSON.stringify(fav));localStorage.setItem('tvd-later',JSON.stringify(later))};
const has=(l,id)=>l.includes(id);
function toggle(listName,id){
  const l=listName==='fav'?fav:later, i=l.indexOf(id), was=i>=0;
  if(was)l.splice(i,1);else l.unshift(id);
  save();
  const nm=byId[id]?byId[id].t:'Title', where=listName==='fav'?'Favourites':'Watch later';
  toast(was?`Removed ${nm} from ${where}`:`Added ${nm} to ${where}`,()=>{toggle(listName,id);rerender()});
  return !was;
}
let toastT;
function toast(msg,undo){toastMsg.textContent=msg;undoBtn.hidden=!undo;undoBtn.onclick=()=>{toastEl.classList.remove('show');undo&&undo()};toastEl.classList.add('show');clearTimeout(toastT);toastT=setTimeout(()=>toastEl.classList.remove('show'),3000)}
const href=(q)=>`${FILE}?${q}`;
const poster=(it,cls='')=>`<div class="poster ${cls} ${it.img?'':'noimg'}" style="--g:${grad(it.t)}">${it.img?`<img src="${it.img}" alt="" loading="lazy">`:''}<span class="pt">${esc(it.t)}</span></div>`;
document.addEventListener('error',e=>{const t=e.target;if(t.tagName==='IMG'&&t.parentElement){t.parentElement.classList.add('noimg');t.remove()}},true);

/* ---------- mock model: episodes (TV) and release (movie) ---------- */
const PRESET={full:['tv44933',0],recent:['tv2993',1],ended:['tv17861',2],upcoming:['tv38052',3],movie:['tt37287335'],'movie-old':['tt0107120'],sparse:['tv55350'],'movie-sparse':['tt37281055'],offline:['tv44933',0],loading:['tv44933',0],error:['tv44933',0],nocache:['tv44933',0]};
const CAST=[['Adam Scott','Mark'],['Britt Lower','Helly'],['Zach Cherry','Dylan'],['Patricia Arquette','Harmony'],['John Turturro','Irving'],['Tramell Tillman','Milchick'],['Christopher Walken','Burt'],['Dichen Lachman','Ms. Casey'],['Jen Tullock','Devon'],['Michael Chernus','Ricken'],['Sarah Bock','Miss Huang'],['Ben Stiller','']];
const EPN=['The Arrival','Cold Open','Fault Lines','Dead Reckoning','Quiet Hours','The Long Way Home','Burn Rate','Last Light'];
function model(it,prof,sparse){
  const m={it,sparse};
  if(sparse){ // every optional field missing
    m.cast=[];m.trailer=false;m.img=null;m.rt=null;m.g=[];m.runtime=null;m.ov=null;m.svc=null;m.eps=[];m.date=null;m.status=null;return m;
  }
  const h=hash(it.id);
  m.img=it.img;m.rt=it.rt||(it.type==='movie'?6+(h%30)/10:null);m.g=it.g;m.ov=OV[h%3];
  m.svc=it.type==='tv'?it.svc:null;
  const hasCast=it.id!=='tv17861'; // ended demo show has no cast data
  m.cast=hasCast?CAST.slice(h%4,h%4+8).map((c,i)=>({name:c[0],char:(it.type==='tv'||i<6)?c[1]:'',photo:it.type==='tv'})):[];
  m.trailer=it.type==='movie'||['tv44933','tv17861','tv38052'].includes(it.id); // TV: only if Cinemeta has one
  m.runtime=it.type==='tv'?[30,45,55,60][h%4]:90+h%60;
  if(it.type==='movie'){
    m.date=it.id==='tt37287335'?at(-12):null; // others: year only
    return m;
  }
  const p=prof===undefined?h%4:prof, S=p===3?Math.max(2,1+h%4):1+h%4;
  m.status=p===2?'Ended':'Ongoing';m.seasons=S;m.eps=[];
  for(let s=1;s<=S;s++)for(let n=1;n<=8;n++){
    let d;
    if(s<S)d=at(-(S-s)*320-(8-n)*7-60);
    else if(p===0)d=n<=4?at(-3-(4-n)*7):n===5?at(4):n===6?at(11):null;
    else if(p===1)d=at(-20-(8-n)*7);
    else if(p===2)d=at(-420-(8-n)*7);
    else d=n===1?at(30):n===2?at(37):null;
    m.eps.push({s,n,name:EPN[(n-1+s)%8],date:d,rt:m.runtime});
  }
  const aired=m.eps.filter(e=>e.date&&e.date<=NOW), fut=m.eps.filter(e=>e.date&&e.date>NOW);
  m.last=aired[aired.length-1]||null;m.next=fut[0]||null;
  return m;
}
const epTag=d=>{const a=daysAgo(d);return a<=7?'new':a<=30?'recent':''};
const sxe=e=>`Season ${e.s}, Episode ${e.n}`;

/* ---------- DETAIL ---------- */
let M, curSeason, ovOpen=false, offlineNote=false;
function similarOf(it){
  const sc=x=>x.g.filter(g=>it.g.includes(g)).length;
  return all.filter(x=>x.type===it.type&&x.id!==it.id).map(x=>[sc(x),x]).filter(a=>a[0]>0).sort((a,b)=>b[0]-a[0]).slice(0,10).map(a=>a[1]);
}
function heroHtml(m,loadingOnly){
  const it=m.it, tv=it.type==='tv';
  const status=tv?(m.status||''):'';
  const kicker=(tv?'TV show':'Movie')+(status?` · ${status}`:'');
  const bits=[];
  const year=m.sparse?it.yr:it.yr; if(year)bits.push(`<span>${year}</span>`);
  if(m.rt)bits.push(`<span class="star">${Number(m.rt).toFixed(1)}</span>`);
  if(m.runtime)bits.push(`<span>${runtimeTxt(m.runtime)}</span>`);
  if(m.svc)bits.push(`<span class="pill">${esc(m.svc)}</span>`);
  let badge='';
  if(tv&&m.last){const t=epTag(m.last.date);badge=t==='new'?'<span class="tag-new">NEW EPISODE</span>':t==='recent'?'<span class="tag-recent">RECENT S'+m.last.s+' E'+m.last.n+'</span>':''}
  if(!tv&&m.date){const t=epTag(m.date);badge=t==='new'?'<span class="tag-new">NEW RELEASE</span>':''}
  const bg=m.img?`url(${m.img}) center/cover, ${grad(it.t)}`:grad(it.t);
  return `<div class="dt-hero"><div class="dt-bg" style="background:${bg}"></div>
   <div class="dt-hrow">${poster({...it,img:m.sparse?null:it.img},'dt-poster')}
    <div class="dt-info"><div class="kicker">${kicker}</div><h1>${esc(it.t)}</h1>
     ${bits.length?`<div class="meta">${bits.join('')}</div>`:''}${badge}</div></div></div>`;
}
function actionsHtml(it,disabled){
  const f=has(fav,it.id),l=has(later,it.id);
  return `<div class="dt-actions">
   <button class="btn dbtn fav-btn ${f?'on':''}" id="bFav" aria-pressed="${f}" ${disabled?'disabled':''}><span class="h">&#9829;</span>${f?'Favourite':'Add to Favourites'}</button>
   <button class="btn dbtn later-btn ${l?'on':''}" id="bLater" aria-pressed="${l}" ${disabled?'disabled':''}>${BOOKMARK(l)}${l?'Saved for later':'Watch later'}</button></div>`;
}
function aboutHtml(m){
  const g=m.g&&m.g.length?`<div class="tags">${m.g.map(x=>`<span class="tag">${esc(x)}</span>`).join('')}</div>`:'';
  const long=m.ov&&m.ov.length>200;
  return `<section class="sec about"><h3>Overview</h3>
   ${m.ov?`<div class="ov ${long?'clamped':''} ${ovOpen?'open':''}" id="ov">${esc(m.ov)}</div>${long?`<button class="ov-more" id="ovMore" aria-expanded="${ovOpen}">${ovOpen?'Less':'More'}</button>`:''}`:'<p class="muted-msg">No description available yet.</p>'}
   ${g}</section>`;
}
function sideHtml(m){
  const it=m.it,tv=it.type==='tv';
  let w;
  if(m.svc){const [c,i]=SVC[m.svc]||['#2A3040','?'];w=`<div class="wcard"><div class="wlogo" style="background:${c};${m.svc==='Hulu'?'color:#06210f':''}">${i}</div><div><b>${esc(m.svc)}</b><small>Streaming service (from TVmaze)</small></div></div>`}
  else w=`<div class="wcard unknown"><div class="wlogo">?</div><div><b>Streaming service unknown</b><small>${tv?'TVmaze does not list a service for this show.':'Movie data has no streaming-service information.'}</small></div></div>`;
  let eps='';
  if(tv){
    if(m.sparse||!m.eps.length)eps=`<div class="eptiles one"><div class="etile none"><div class="kicker">Episodes</div><b>No episode information yet</b></div></div>`;
    else{
      const last=m.last?`<div class="etile ${epTag(m.last.date)==='new'?'newer':''}"><div class="kicker">Last aired ${epTag(m.last.date)==='new'?'<span class="tag-new">NEW</span>':epTag(m.last.date)==='recent'?'<span class="tag-recent">RECENT</span>':''}</div><b>${sxe(m.last)}</b><span>${esc(m.last.name)} · ${fmtDay(m.last.date)}</span></div>`:'';
      const next=m.next?`<div class="etile soon"><div class="kicker">Coming soon</div><b>${sxe(m.next)}</b><span>${esc(m.next.name)} · ${fmtDay(m.next.date)}</span></div>`
        :`<div class="etile none"><div class="kicker">Next episode</div><b>${m.status==='Ended'?'Show has ended':'No upcoming episode with a known date'}</b></div>`;
      eps=`<div class="eptiles ${last?'':'one'}">${last}${next}</div>`;
    }
  }else{
    const rel=m.date?`${fmtDay(m.date)} ${m.date.getFullYear()}`:(it.yr||'');
    eps=rel?`<div class="eptiles one"><div class="etile ${m.date&&epTag(m.date)==='new'?'newer':''}"><div class="kicker">Release ${m.date&&epTag(m.date)==='new'?'<span class="tag-new">NEW</span>':''}</div><b>${m.date?'Released '+rel:'Released '+rel}</b><span>${m.date?'':'Only the year is known'}</span></div></div>`:'';
  }
  return `<section class="sec"><h3>Where to watch</h3>${w}${eps}</section>`;
}
const initials=n=>n.split(' ').map(w=>w[0]).slice(0,2).join('');
function trailerHtml(m,offline){
  if(!m.trailer)return '';
  const bg=m.img?`url(${m.img}) center/cover, ${grad(m.it.t)}`:grad(m.it.t);
  return `<section class="sec"><h3>Trailer</h3><button class="trailer ${offline?'off':''}" id="bTrailer" ${offline?'disabled aria-disabled="true"':''}><span class="tr-th" style="background:${bg}"><span class="play">&#9654;</span></span><span class="tr-txt"><b>Watch trailer</b><small>${offline?'Connect to Wi-Fi to watch the trailer.':'Opens YouTube outside the app'}</small></span><span class="ext" aria-hidden="true">&#8599;</span></button></section>`;
}
function castHtml(m){
  if(!m.cast||!m.cast.length)return '';
  const items=m.cast.map(c=>`<div class="person"><div class="avatar" style="background:${grad(c.name)}">${initials(c.name)}</div><b>${esc(c.name)}</b>${c.char?`<span>${esc(c.char)}</span>`:''}</div>`).join('');
  return `<div class="row span2"><div class="row-head"><h3>Cast<small>${m.it.type==='tv'?'From TVmaze':'From Cinemeta'}</small></h3></div><div class="track">${items}</div></div>`;
}
function similarHtml(m,mode){
  const tv=m.it.type==='tv', title=tv?'Similar shows':'Similar movies';
  if(m.sparse)return ''; // nothing to base it on: row hidden, no empty box
  if(mode==='offline-nosaved')return `<section class="sec span2"><div class="sec-h">${title}</div><div class="empty" style="margin:0">Connect to Wi-Fi to see ${tv?'similar shows':'similar movies'}.</div></section>`;
  const list=similarOf(m.it); if(!list.length)return '';
  const cards=list.map(x=>`<a class="card" href="${href('state=full&id='+x.id)}" style="text-decoration:none;color:inherit"><div class="poster ${x.img?'':'noimg'}" style="--g:${grad(x.t)}">${x.img?`<img src="${x.img}" alt="" loading="lazy">`:''}<span class="pt">${esc(x.t)}</span><button class="heart ${has(fav,x.id)?'on':''}" data-fav="${x.id}" aria-label="Favourite ${esc(x.t)}">&#9829;</button></div><div class="cap">${esc(x.t)}<span>${[x.type==='tv'?x.svc:null,x.g[0],x.yr].filter(Boolean).join(' · ')}</span></div></a>`).join('');
  return `<div class="row span2"><div class="row-head"><h3>${title}<small>Because of ${esc(m.it.g.slice(0,2).join(' and ')||m.it.t)}</small></h3></div><div class="track">${cards}</div></div>`;
}
function barHtml(it){return `<div class="dt-bar" id="bar"><button class="back" id="back" aria-label="Back">&#8592;</button><span class="t">${esc(it.t)}</span></div>`}

function renderDetail(){
  dev.classList.add('detail-view');
  const preset=PRESET[state]||PRESET.full;
  const id=Q.get('id')||preset[0], it=byId[id]||byId[preset[0]];
  const prof=Q.get('id')?(id==='tv44933'?0:undefined):preset[1];
  const sparse=state==='sparse'||state==='movie-sparse';
  M=model(it,prof,sparse);
  offlineNote=state==='offline';
  if(state==='loading'||state==='error'||state==='nocache'){
    const known={...M,rt:null,runtime:null,svc:null,g:[],ov:null,eps:[],status:null,last:null,date:null,img:it.img};
    let body;
    if(state==='loading')body=`<div class="progress-line" style="margin-top:var(--s4)" role="progressbar" aria-label="Loading details"></div>
      <section class="sec"><div class="sk sk-line" style="width:30%"></div><div class="sk sk-line"></div><div class="sk sk-line"></div><div class="sk sk-line" style="width:70%"></div></section>
      <section class="sec"><div class="sk" style="height:68px;border-radius:var(--r-lg)"></div></section>
      <section class="sec"><div class="eptiles"><div class="sk" style="height:84px;border-radius:var(--r-lg)"></div><div class="sk" style="height:84px;border-radius:var(--r-lg)"></div></div></section>`;
    else if(state==='error')body=`<div class="errbox" role="alert"><div class="big">!</div><h3>Couldn't load this ${it.type==='tv'?'show':'movie'}</h3><p>Something went wrong while loading the details. Nothing is saved for this title yet.</p><div class="row-btns"><button class="btn primary" id="retry">Retry</button></div></div>`;
    else body=`<div class="errbox"><div class="big">&#9889;</div><h3>Connect to Wi-Fi to load details</h3><p>Details load on Wi-Fi only and this title is not saved on your device yet. You can still use the buttons above.</p><div class="row-btns"><button class="btn primary" id="mobileOnce">Load with mobile data (this once)</button></div></div>`;
    main.innerHTML=`<div class="dt">${barHtml(it)}<div class="dt-l">${heroHtml(known)}${actionsHtml(it,false)}</div><div class="dt-r">${body}</div></div>`;
    bindCommon(it);
    const goFull=()=>{location.search='?state=full&id='+it.id};
    const r=document.getElementById('retry');if(r)r.onclick=()=>{location.search='?state=loading&id='+it.id;};
    const mo=document.getElementById('mobileOnce');if(mo)mo.onclick=()=>{location.search='?state=loading&id='+it.id};
    if(state==='loading'&&Q.get('auto')!=='0'&&Q.get('hold')!=='1'){/* stays on skeleton for review */}
    return;
  }
  drawDetail();
}
function drawDetail(){
  const it=M.it;
  const note=offlineNote?`<div class="dnote">Offline - showing details saved ${M.it.type==='tv'?'3 days ago':'5 days ago'}. Episodes and similar titles refresh when you are on Wi-Fi.</div>`:'';
  const right=`${note}${aboutHtml(M)}${trailerHtml(M,offlineNote)}${sideHtml(M)}${castHtml(M)}${similarHtml(M,'ok')}`;
  main.innerHTML=`<div class="dt">${barHtml(it)}<div class="dt-l">${heroHtml(M)}${actionsHtml(it)}</div><div class="dt-r">${right}</div></div>`;
  bindCommon(it);bindDetail(it);
}
function bindCommon(it){
  document.getElementById('back').onclick=()=>{history.length>1?history.back():(location.href='../home/index.html')};
  const bf=document.getElementById('bFav'),bl=document.getElementById('bLater');
  if(bf)bf.onclick=()=>{const on=toggle('fav',it.id);bf.classList.toggle('on',on);bf.setAttribute('aria-pressed',on);bf.lastChild.textContent=on?'Favourite':'Add to Favourites'};
  if(bl)bl.onclick=()=>{const on=toggle('later',it.id);bl.classList.toggle('on',on);bl.setAttribute('aria-pressed',on);bl.innerHTML=BOOKMARK(on)+(on?'Saved for later':'Watch later')};
  const bar=document.getElementById('bar');
  if(!dev.classList.contains('land'))main.addEventListener('scroll',()=>bar.classList.toggle('solid',main.scrollTop>230));
}
function bindDetail(it){
  const tb=document.getElementById('bTrailer');if(tb)tb.onclick=()=>toast('Opening trailer in YouTube...');
  const mb=document.getElementById('ovMore');
  if(mb)mb.onclick=()=>{ovOpen=!ovOpen;document.getElementById('ov').classList.toggle('open',ovOpen);mb.textContent=ovOpen?'Less':'More';mb.setAttribute('aria-expanded',ovOpen)};
  main.querySelectorAll('.heart[data-fav]').forEach(h=>h.onclick=e=>{e.preventDefault();e.stopPropagation();h.classList.toggle('on',toggle('fav',h.dataset.fav))});
}

/* ---------- MY LIST ---------- */
let listName=state.startsWith('later')||state==='empty-later'?'later':'fav';
let sec=state.endsWith('movies')||state==='empty-section'?'movies':'tv';
let forceEmpty=state==='empty-fav'?'fav':state==='empty-later'?'later':null;
function itemsFor(l,s){
  if(forceEmpty===l)return [];
  return (l==='fav'?fav:later).map(id=>byId[id]).filter(x=>x&&(s==='tv'?x.type==='tv':x.type==='movie'));
}
function listModel(it){return model(it,it.id==='tv44933'?0:undefined,false)}
function groupOf(m){
  if(m.it.type==='movie')return m.date&&epTag(m.date)==='new'?1:3;
  if(m.last&&epTag(m.last.date)==='new')return 1;
  if(m.next&&m.status!=='Ended')return 2;return 3;
}
function sortList(arr){return arr.map(listModel).sort((a,b)=>groupOf(a)-groupOf(b)||a.it.t.localeCompare(b.it.t))}
function epLine(m){
  if(m.it.type==='movie')return m.date&&epTag(m.date)==='new'?['new',`New release: ${fmtDay(m.date)}`]:['none','Released '+(m.it.yr||'date unknown')];
  if(m.last&&epTag(m.last.date)==='new')return ['new',`New episode: ${sxe(m.last)}`];
  if(m.next)return ['soon',`Coming soon: ${fmtDay(m.next.date)} - ${sxe(m.next)}`];
  if(m.last&&epTag(m.last.date)==='recent')return ['recent',`Recent episode: ${sxe(m.last)}`];
  return ['none','No new or upcoming episodes known'];
}
function cardHtml(m){
  const it=m.it,[k,txt]=epLine(m),inOther=listName==='fav'?has(later,it.id):has(fav,it.id);
  const btn=listName==='fav'
    ?`<button class="heart on" data-rm="${it.id}" aria-label="Remove ${esc(it.t)} from Favourites">&#9829;</button>`
    :`<button class="heart later on" data-rm="${it.id}" aria-label="Remove ${esc(it.t)} from Watch later">${BOOKMARK(true)}</button>`;
  return `<div class="li" data-open="${it.id}">${poster(it).replace('</div>',(k==='new'?'<span class="badge-new">NEW</span>':k==='recent'?'<span class="badge-new recent">RECENT</span>':'')+'</div>')}
   <div class="li-body"><h4>${esc(it.t)}</h4><div class="li-meta">${[it.type==='tv'?it.svc:null,it.g[0],it.yr].filter(Boolean).join(' · ')}</div>
   <div class="li-ep ${k}"><i></i><span>${txt}</span></div></div>${btn}
   ${inOther?`<span class="both">${listName==='fav'?BOOKMARK(true).replace('<svg','<svg width="12" height="12"'):'<b>&#9829;</b>'}${listName==='fav'?'Also in Watch later':'Also a Favourite'}</span>`:''}</div>`;
}
function renderMyList(){
  const items=itemsFor(listName,sec), other=itemsFor(listName,sec==='tv'?'movies':'tv');
  const cnt=(l,s)=>itemsFor(l,s).length;
  const lname=listName==='fav'?'Favourites':'Watch later', sname=sec==='tv'?'TV shows':'movies';
  let body;
  if(!items.length){
    const icon=listName==='fav'?'<div class="big">&#9829;</div>':`<div class="big later">${BOOKMARK(false)}</div>`;
    const title=other.length?`No ${sname} in ${lname}`:(listName==='fav'?'No favourites yet':'Nothing saved for later');
    const txt=other.length?`You have ${other.length} ${sec==='tv'?'movie':'TV show'}${other.length>1?'s':''} here. Switch the section to see ${other.length>1?'them':'it'}.`
      :(listName==='fav'?'Tap the heart on any show or movie to follow it. Favourites get new-episode alerts.':'Open a show or movie and tap Watch later to keep it here for when you have time.');
    const action=other.length?`<button class="btn primary" id="switchSec">Show ${sec==='tv'?'movies':'TV shows'}</button>`:`<a class="btn primary" href="../home/index.html">Find something to watch</a>`;
    body=`<div class="empty-state">${icon}<h3>${title}</h3><p>${txt}</p>${action}</div>`;
  }else body=`<div class="list-grid">${sortList(items).map(cardHtml).join('')}</div>`;
  const total=itemsFor(listName,'tv').length+itemsFor(listName,'movies').length;
  main.innerHTML=`<div class="screen-bar"><h2>My List<small>${items.length} in ${lname} · ${sec==='tv'?'TV Shows':'Movies'}${total!==items.length?` (${total} in both sections)`:''}</small></h2></div>
   <div class="ml-toggles">
    <div class="seg" id="segList" data-v="${listName==='fav'?'fav':'later'}" role="tablist" aria-label="List"><span class="thumb"></span><button data-l="fav" class="${listName==='fav'?'on':''}">Favourites<i>${cnt('fav',sec)}</i></button><button data-l="later" class="${listName==='later'?'on':''}">Watch later<i>${cnt('later',sec)}</i></button></div>
    <div class="seg" id="segSec" data-v="${sec}" role="tablist" aria-label="Section"><span class="thumb"></span><button data-s="tv" class="${sec==='tv'?'on':''}">TV Shows</button><button data-s="movies" class="${sec==='movies'?'on':''}">Movies</button></div></div>
   ${body}`;
  main.querySelectorAll('[data-l]').forEach(b=>b.onclick=()=>{listName=b.dataset.l;renderMyList()});
  main.querySelectorAll('[data-s]').forEach(b=>b.onclick=()=>{sec=b.dataset.s;renderMyList()});
  const sw=document.getElementById('switchSec');if(sw)sw.onclick=()=>{sec=sec==='tv'?'movies':'tv';renderMyList()};
  main.querySelectorAll('.li').forEach(c=>c.onclick=e=>{if(e.target.closest('[data-rm]'))return;location.search='?state=full&id='+c.dataset.open});
  main.querySelectorAll('[data-rm]').forEach(b=>b.onclick=e=>{e.stopPropagation();forceEmpty=null;toggle(listName,b.dataset.rm);renderMyList()});
}
function rerender(){view==='mylist'?renderMyList():(M&&state!=='loading'&&state!=='error'&&state!=='nocache'&&drawDetail())}

/* ---------- boot ---------- */
document.querySelectorAll('[data-nav]').forEach(b=>b.onclick=()=>{
  if(b.dataset.nav==='home')location.href='../home/'+FILE; else location.search='?v=mylist';
});
document.querySelectorAll('[data-nav="list"]').forEach(b=>b.classList.toggle('active',view==='mylist'));
document.querySelectorAll('[data-nav="home"]').forEach(b=>b.classList.toggle('active',false));
document.querySelectorAll('.viewer-bar [data-st]').forEach(a=>{const cur=(view==='mylist'?'v=mylist&state='+state:'state='+state);if(a.getAttribute('href').endsWith('?'+cur))a.classList.add('cur')});
view==='mylist'?renderMyList():renderDetail();
})();

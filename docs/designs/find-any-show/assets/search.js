/* TV Guide - Search mockup. Reuses the Home design's search presentation (results heading, poster grid, heart, filter panel).
   Only the loading line, no-results text, mobile-data prompt and error message are new. Demo data only. */
(function(){
const PAL=['#6d3df0','#e0457b','#1fa2c9','#f08a2e','#2bb673','#c0392b','#5b6ee1','#9b59b6'];
const grad=t=>{let h=0;for(const c of t)h=(h*31+c.charCodeAt(0))%8;return `linear-gradient(160deg,${PAL[h]},#10131c)`;};
const $=(s,r=document)=>r.querySelector(s);
const esc=s=>String(s).replace(/&/g,'&amp;').replace(/</g,'&lt;');
const SERVICES=['Netflix','HBO','Apple TV+','Prime Video','Disney+','Hulu'];
const GENRES=['Drama','Comedy','Action','Thriller','Sci-Fi','Fantasy','Crime','Horror','Mystery','Adventure'];
const params=new URLSearchParams(location.search);
const S={state:params.get('state')||'results',q:'',kind:'tv',svc:new Set(),genre:new Set(),open:false,mobile:false,favs:new Set(['tv82']),timers:[],liveStarted:false};

// Fake online hits (TVmaze / Cinemeta), keyed by query and section.
const ONLINE={
 dark:{tv:[{id:'o1',t:'Dark Matter',svc:'Apple TV+',g:['Drama','Sci-Fi','Thriller'],img:'https://static.tvmaze.com/uploads/images/medium_portrait/562/1405888.jpg'},
           {id:'o2',t:'Dark Winds',svc:'AMC',g:['Crime','Drama','Mystery']},{id:'o3',t:'Dark Angel',svc:'Fox',g:['Action','Sci-Fi','Thriller']}],
       movies:[{id:'m1',t:'The Dark Knight',g:['Action','Crime','Drama']},{id:'m2',t:'Darkest Hour',g:['Drama','History']},{id:'m3',t:'Dark City',g:['Mystery','Sci-Fi']}]},
 severance:{tv:[{id:'s1',t:'Severance',svc:'Apple TV+',g:['Drama','Mystery','Sci-Fi']}],movies:[{id:'s2',t:'Severance',g:['Comedy','Horror']}]}
};
// Filters apply to search: genre in both sections, service in TV only (same rule as Home).
const useSvc=()=>S.kind==='tv';
const pass=t=>(!useSvc()||!S.svc.size||S.svc.has(t.svc))&&(!S.genre.size||t.g.some(g=>S.genre.has(g)));
const filterCount=()=>S.genre.size+(useSvc()?S.svc.size:0);
const localAll=q=>q.length<2?[]:TVG_DATA[S.kind].filter(t=>t.t.toLowerCase().includes(q.toLowerCase()));
const onlineAll=q=>{const k=Object.keys(ONLINE).find(k=>q.toLowerCase().includes(k));const l=localAll(q).map(t=>t.t);return (k?ONLINE[k][S.kind]:[]).filter(t=>!l.includes(t.t));};
const word=()=>S.kind==='tv'?'shows':'movies';

// Same card as Home (poster, heart, caption).
function card(t){
 const fav=S.favs.has(t.id);
 return `<div class="card" data-id="${t.id}"><div class="poster" style="--g:${grad(t.t)}">${t.img?`<img src="${t.img}" alt="" loading="lazy" referrerpolicy="no-referrer" onerror="this.parentNode.classList.add('noimg');this.remove()">`:''}<span class="pt">${esc(t.t)}</span><button class="heart ${fav?'on':''}" data-heart="${t.id}" aria-label="Favourite" title="Favourite">&#9829;</button></div><div class="cap">${esc(t.t)}<span>${esc((t.svc?t.svc+' · ':'')+t.g[0])}</span></div></div>`;
}
const box=(msg,btns='')=>`<div class="empty">${msg}${btns?`<div class="sv-actions">${btns}</div>`:''}</div>`;

function view(){
 const st=S.state==='empty-filters'?'empty':S.state==='filtered'?'results':S.state, q=S.q;
 const all=[...localAll(q),...(st==='results'||st==='loading'||st==='error'?onlineAll(q):[])].filter(pass);   // one list, local first (not visible)
 const head=`<section class="row"><div class="row-head"><h3>Results for "${esc(q)}"<small>${st==='loading'?'Searching…':all.length+' '+word()+' found'}</small></h3>${st==='offline-local'?'<button class="sv-link" data-act="mobile-online">Search online with mobile data</button>':''}</div>`;
 const grid=all.length?`<div class="grid">${all.map(card).join('')}</div>`:'';
 if(st==='loading')return head+`<div class="sv-prog" role="progressbar" aria-label="Searching online"></div>`+grid+'</section>';
 if(st==='offline')return head+box('<b>Search using mobile data for this one search?</b><br>You are not on Wi-Fi and nothing saved on this device matches.','<button class="btn primary" data-act="mobile-go">Search</button><button class="btn ghost" data-act="mobile-cancel">Cancel</button>')+'</section>';
 if(st==='offline-local')return head+grid+'</section>';   // saved matches only; one-off online search offered in the heading
 if(st==='skipped')return head+box('Nothing found on this device. Connect to Wi-Fi to search online.')+'</section>';
 if(st==='error')return head+grid+box('Search failed or timed out.','<button class="btn primary" data-act="retry">Retry</button>')+'</section>';
 if(st==='empty'||!all.length){
  const hidden=filterCount()&&(localAll(q).length+onlineAll(q).length)>0;
  return head+box(hidden?'Nothing found with the current filters. Adjust or clear the filters.':'Nothing found. Titles are searched in English only; check the spelling.')+'</section>';
 }
 return head+grid+'</section>';
}
function filterPanel(){
 return `<div><div class="filter-card">${useSvc()?`<div><h4>Network / service</h4><div class="chips">${SERVICES.map(s=>`<button class="chip ${S.svc.has(s)?'on':''}" data-s="${s}">${s}</button>`).join('')}</div></div>`:''}<div><h4>Genre</h4><div class="chips">${GENRES.map(s=>`<button class="chip ${S.genre.has(s)?'on':''}" data-g="${s}">${s}</button>`).join('')}</div></div><button class="btn-block" data-act="clear">Clear all filters</button></div></div>`;
}
function render(){
 $('#q').value=S.q;$('#qx').hidden=!S.q;
 $('#searchView').innerHTML=S.q.length<2?'':view();
 $('#filters').innerHTML=filterPanel();$('#filters').classList.toggle('open',S.open);
 $('#ftoggle').classList.toggle('on',S.open||filterCount()>0);
 const fb=$('#fbadge');fb.hidden=!filterCount();fb.textContent=filterCount();
 $('.seg').dataset.v=S.kind;document.querySelectorAll('.seg button').forEach(x=>x.classList.toggle('on',x.dataset.v===S.kind));
 document.querySelectorAll('.viewer-bar [data-st]').forEach(a=>a.classList.toggle('cur',a.dataset.st===S.state));
}

// Live demo: instant local results, 400ms debounce, new input cancels the previous online search, 10s timeout (simulated: query containing "error").
function live(q,{mobileOk=false}={}){
 S.timers.forEach(clearTimeout);S.timers=[];S.q=q;S.liveStarted=true;
 S.state='results';render();
 if(q.length<2)return;
 S.timers.push(setTimeout(()=>{
  if(S.mobile&&!mobileOk){S.state=localAll(q).filter(pass).length?'offline-local':'offline';return render();}
  S.state='loading';render();
  S.timers.push(setTimeout(()=>{
   S.state=q.includes('error')?'error':(onlineAll(q).filter(pass).length||localAll(q).filter(pass).length?'results':'empty');render();
  },1400));
 },400));
}
const refresh=()=>S.liveStarted?live(S.q):render();

document.addEventListener('input',e=>{if(e.target.id==='q')live(e.target.value.trim());});
document.addEventListener('click',e=>{
 const b=e.target.closest('button');if(!b)return;
 if(b.id==='qx'){live('');$('#q').focus();return;}
 if(b.dataset.s){S.svc.has(b.dataset.s)?S.svc.delete(b.dataset.s):S.svc.add(b.dataset.s);return refresh();}
 if(b.dataset.g){S.genre.has(b.dataset.g)?S.genre.delete(b.dataset.g):S.genre.add(b.dataset.g);return refresh();}
 if(b.dataset.act==='clear'){S.svc.clear();S.genre.clear();return refresh();}
 if(b.dataset.act==='retry'||b.dataset.act==='mobile-go'||b.dataset.act==='mobile-online')return live(S.q,{mobileOk:true});
 if(b.dataset.act==='mobile-cancel'){S.state='skipped';return render();}
 if(b.dataset.heart){const id=b.dataset.heart,was=S.favs.has(id);was?S.favs.delete(id):S.favs.add(id);render();toast(was?'Removed from Favourites':'Added to Favourites',()=>{was?S.favs.add(id):S.favs.delete(id);render();});return;}
 if(b.closest('.seg')&&b.dataset.v){S.kind=b.dataset.v;return refresh();}
 if(b.id==='ftoggle'){S.open=!S.open;return render();}
 if(b.id==='mobiletoggle'){S.mobile=!S.mobile;b.textContent=S.mobile?'Mobile data: ON':'Simulate mobile data';}
});
let tt;function toast(m,undo){const t=$('#toast');$('#toastmsg').textContent=m;const u=$('#undo');u.hidden=!undo;u.onclick=()=>{undo&&undo();t.classList.remove('show');};t.classList.add('show');clearTimeout(tt);tt=setTimeout(()=>t.classList.remove('show'),3000);}
document.querySelectorAll('[data-nav]').forEach(n=>n.classList.toggle('active',n.dataset.nav==='home'));

const preset=window.SEARCH_PRESETS[S.state];
if(S.state==='live'){S.state='results';S.q='';render();}
else{S.q=preset.q;(preset.genre||[]).forEach(g=>S.genre.add(g));if(preset.open)S.open=true;if(preset.mobile)S.mobile=true;render();}
})();

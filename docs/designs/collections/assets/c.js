(function(){
var I={
home:"M10 20v-6h4v6h5v-8h3L12 3 2 12h3v8z",
like:"M1 21h4V9H1v12zm22-11c0-1.1-.9-2-2-2h-6.31l.95-4.57.03-.32c0-.41-.17-.79-.44-1.06L14.17 1 7.59 7.59C7.22 7.95 7 8.45 7 9v10c0 1.1.9 2 2 2h9c.83 0 1.54-.5 1.84-1.22l3.02-7.05c.09-.23.14-.47.14-.73v-2z",
later:"M17 3H7c-1.1 0-1.99.9-1.99 2L5 21l7-3 7 3V5c0-1.1-.9-2-2-2z",
more:"M6 10c-1.1 0-2 .9-2 2s.9 2 2 2 2-.9 2-2-.9-2-2-2zm12 0c-1.1 0-2 .9-2 2s.9 2 2 2 2-.9 2-2-.9-2-2-2zm-6 0c-1.1 0-2 .9-2 2s.9 2 2 2 2-.9 2-2-.9-2-2-2z",
swap:"M16 17.01V10h-2v7.01h-3L15 21l4-3.99h-3zM9 3L5 6.99h3V14h2V6.99h3L9 3z",
share:"M18 16.08c-.76 0-1.44.3-1.96.77L8.91 12.7c.05-.23.09-.46.09-.7s-.04-.47-.09-.7l7.05-4.11c.54.5 1.25.81 2.04.81 1.66 0 3-1.34 3-3s-1.34-3-3-3-3 1.34-3 3c0 .24.04.47.09.7L8.04 9.81C7.5 9.31 6.79 9 6 9c-1.66 0-3 1.34-3 3s1.34 3 3 3c.79 0 1.5-.31 2.04-.81l7.12 4.16c-.05.21-.08.43-.08.65 0 1.61 1.31 2.92 2.92 2.92s2.92-1.31 2.92-2.92-1.31-2.92-2.92-2.92z",
check:"M9 16.17L4.83 12l-1.42 1.41L9 19 21 7l-1.41-1.41z",
close:"M19 6.41L17.59 5 12 10.59 6.41 5 5 6.41 10.59 12 5 17.59 6.41 19 12 13.41 17.59 19 19 17.59 13.41 12z",
warn:"M1 21h22L12 2 1 21zm12-3h-2v-2h2v2zm0-4h-2v-4h2v4z",
file:"M14 2H6c-1.1 0-2 .9-2 2v16c0 1.1.9 2 2 2h12c1.1 0 2-.9 2-2V8l-6-6zm-1 7V3.5L18.5 9H13z",
chev:"M10 6L8.59 7.41 13.17 12l-4.58 4.59L10 18l6-6z",
down:"M7.41 8.59L12 13.17l4.59-4.58L18 10l-6 6-6-6 1.41-1.41z",
info:"M12 2C6.48 2 2 6.48 2 12s4.48 10 10 10 10-4.48 10-10S17.52 2 12 2zm1 15h-2v-6h2v6zm0-8h-2V7h2v2z",
folder:"M10 4H4c-1.1 0-1.99.9-1.99 2L2 18c0 1.1.9 2 2 2h16c1.1 0 2-.9 2-2V8c0-1.1-.9-2-2-2h-8l-2-2z",
thumbdown:"M15 3H6c-.83 0-1.54.5-1.84 1.22l-3.02 7.05c-.09.23-.14.47-.14.73v2c0 1.1.9 2 2 2h6.31l-.95 4.57-.03.32c0 .41.17.79.44 1.06L9.83 23l6.59-6.59c.36-.36.58-.86.58-1.41V5c0-1.1-.9-2-2-2zm4 0v12h4V3h-4z",
coll:"M4 6H2v14c0 1.1.9 2 2 2h14v-2H4V6zm16-4H8c-1.1 0-2 .9-2 2v12c0 1.1.9 2 2 2h12c1.1 0 2-.9 2-2V4c0-1.1-.9-2-2-2zm-8 12.5v-9l6 4.5-6 4.5z",
add:"M19 13h-6v6h-2v-6H5v-2h6V5h2v6h6v2z",
edit:"M3 17.25V21h3.75L17.81 9.94l-3.75-3.75L3 17.25zM20.71 7.04c.39-.39.39-1.02 0-1.41l-2.34-2.34c-.39-.39-1.02-.39-1.41 0l-1.83 1.83 3.75 3.75 1.83-1.83z",
del:"M6 19c0 1.1.9 2 2 2h8c1.1 0 2-.9 2-2V7H6v12zM19 4h-3.5l-1-1h-5l-1 1H5v2h14V4z",
dots:"M12 8c1.1 0 2-.9 2-2s-.9-2-2-2-2 .9-2 2 .9 2 2 2zm0 2c-1.1 0-2 .9-2 2s.9 2 2 2 2-.9 2-2-.9-2-2-2zm0 6c-1.1 0-2 .9-2 2s.9 2 2 2 2-.9 2-2-.9-2-2-2z",
back:"M20 11H7.83l5.59-5.59L12 4l-8 8 8 8 1.41-1.41L7.83 13H20v-2z",
sort:"M3 18h6v-2H3v2zM3 6v2h18V6H3zm0 7h12v-2H3v2z",
search:"M15.5 14h-.79l-.28-.27C15.41 12.59 16 11.11 16 9.5 16 5.91 13.09 3 9.5 3S3 5.91 3 9.5 5.91 16 9.5 16c1.61 0 3.09-.59 4.23-1.57l.27.28v.79l5 4.99L20.49 19l-4.99-5zm-6 0C7.01 14 5 11.99 5 9.5S7.01 5 9.5 5 14 7.01 14 9.5 11.99 14 9.5 14z"};
function ic(n,s){return '<svg viewBox="0 0 24 24"'+(s?' style="width:'+s+'px;height:'+s+'px"':'')+'><path d="'+I[n]+'"/></svg>'}
function hue(s){var h=0;for(var i=0;i<s.length;i++)h=(h*31+s.charCodeAt(i))%360;return h}
function grad(s){var h=hue(s);return 'linear-gradient(160deg,hsl('+h+',55%,38%),hsl('+(h+50)%360+',50%,16%))'}
function th(s,cls){return '<div class="'+cls+'" style="background:'+grad(s)+'"></div>'}
function plural(n,w){return n+' '+w+(n===1?'':'s')}
function esc(s){return String(s).replace(/&/g,'&amp;').replace(/</g,'&lt;').replace(/"/g,'&quot;')}

/* ---------- sample data (consistent across screens) ---------- */
// name: [type, year, genre, service, episode text, episode kind, source list]
var T={
'Andor':['TV','2022','Drama','Disney+','New episode: Season 2, Episode 12','new','Liked'],
'Slow Horses':['TV','2022','Thriller','Apple TV+','Coming soon: Wed 12 Nov 2026 - Season 5, Episode 1','soon','Liked'],
'Silo':['TV','2023','Sci-Fi','Apple TV+','No new or upcoming episodes known','none','Watch later'],
'Foundation':['TV','2021','Sci-Fi','Apple TV+','No new or upcoming episodes known','none','Watch later'],
'Fallout':['TV','2024','Sci-Fi','Prime Video','Coming soon: Fri 20 Nov 2026 - Season 2, Episode 5','soon','Liked'],
'Severance':['TV','2022','Drama','Apple TV+','No new or upcoming episodes known','none','Liked'],
'Dark':['TV','2017','Mystery','Netflix','No new or upcoming episodes known','none',''],
'Shogun':['TV','2024','Drama','Disney+','No new or upcoming episodes known','none','Liked'],
'The Bear':['TV','2022','Comedy','Disney+','New episode: Season 4, Episode 10','new','Watch later'],
'Arrival':['Movie','2016','Sci-Fi','','','','Liked'],
'Past Lives':['Movie','2023','Drama','','','','Liked'],
'Dune':['Movie','2021','Sci-Fi','','','','Liked'],
'Heat':['Movie','1995','Crime','','','','Watch later'],
'Anora':['Movie','2024','Comedy','','','','Watch later'],
'Challengers':['Movie','2024','Drama','','','','Watch later'],
'Coco':['Movie','2017','Animation','','','',''],
'Up':['Movie','2009','Animation','','','',''],
'Paddington 2':['Movie','2017','Family','','','',''],
'Moana':['Movie','2016','Adventure','','','','Watch later'],
'Encanto':['Movie','2021','Family','','','',''],
'Shrek':['Movie','2001','Comedy','','','','']};
var COLS0=[
 {id:'sun',name:'Sunday night',created:5,tv:['Andor','Slow Horses','Silo'],mv:['Arrival','Past Lives','Dune','Heat']},
 {id:'sci',name:'Sci-fi picks',created:4,tv:['Foundation','Fallout','Severance','Dark'],mv:['Arrival','Dune']},
 {id:'fam',name:'Family movie night',created:3,tv:[],mv:['Coco','Up','Paddington 2','Moana','Encanto','Shrek']},
 {id:'bin',name:'Binge in 2027',created:2,tv:['Shogun','Severance','Dark','The Bear','Foundation'],mv:[]},
 {id:'some',name:'Someday',created:1,tv:[],mv:[]}];
var MINE={liked:8,later:5,disliked:6};
var CANDS=['Andor','Slow Horses','Silo','Foundation','Fallout','Severance','Shogun','The Bear','Arrival','Past Lives','Dune','Heat','Anora','Challengers','Moana','Dark','Coco'];
/* import file: items = titles NOT yet on this phone, overlap = titles already there */
var FILE_FULL=[
 {k:'liked',kind:'list',name:'Liked',icon:'like',mine:8,overlap:4,items:[['Andor','TV','2022'],['Slow Horses','TV','2022'],['Shogun','TV','2024'],['Arrival','Movie','2016'],['Past Lives','Movie','2023']],clash:{n:1,t:'1 title in the file is Disliked on this phone. It will be Liked instead (a title cannot be both).'}},
 {k:'later',kind:'list',name:'Watch later',icon:'later',mine:5,overlap:2,items:[['Silo','TV','2023'],['Fallout','TV','2024'],['Anora','Movie','2024'],['Heat','Movie','1995']]},
 {k:'disliked',kind:'list',name:'Disliked',icon:'thumbdown',mine:6,overlap:3,items:[['Love Island','TV','2015'],['Emily in Paris','TV','2020'],['Cats','Movie','2019']],clash:{n:2,t:'2 of these are in your Liked list. They will be removed from Liked (a title cannot be both).'}},
 {k:'c-sun',kind:'col',name:'Sunday night',icon:'coll',exists:true,mine:7,overlap:3,items:[['Shogun','TV','2024'],['Anora','Movie','2024'],['Challengers','Movie','2024']]},
 {k:'c-road',kind:'col',name:'Road trip',icon:'coll',exists:false,mine:0,overlap:0,items:[['Heat','Movie','1995'],['Dune','Movie','2021'],['Fallout','TV','2024'],['Up','Movie','2009']]},
 {k:'c-fam',kind:'col',name:'Family movie night',icon:'coll',exists:true,mine:6,overlap:6,items:[]}];
var FILE_ONE=[FILE_FULL[3]];
var NEWESTID=10;

/* ---------- device and state ---------- */
var body=document.body,W=+body.dataset.w,H=+body.dataset.h,NAME=body.dataset.name;
var q=new URLSearchParams(location.search);
var rail=W>=600,wide=W>=700,expanded=W>=900,phoneLand=H<500;
var S={};
function clone(o){return JSON.parse(JSON.stringify(o))}
function col(id){for(var i=0;i<S.cols.length;i++)if(S.cols[i].id===id)return S.cols[i];return null}
function cnt(c){return c.tv.length+c.mv.length}
function genresOf(c){var m={},order=[];c.tv.concat(c.mv).forEach(function(n){var g=T[n]&&T[n][2];if(!g)return;if(!(g in m)){m[g]=0;order.push(g)}m[g]++});
 order.sort(function(a,b){return m[b]-m[a]});return order}
function countsText(c){var p=[];if(c.tv.length)p.push(plural(c.tv.length,'TV show'));if(c.mv.length)p.push(plural(c.mv.length,'movie'));return p.length?p.join(' - '):'Empty'}
function sorted(){var a=S.cols.slice();
 if(S.sort==='name')a.sort(function(x,y){return x.name.toLowerCase()<y.name.toLowerCase()?-1:1});
 else if(S.sort==='count')a.sort(function(x,y){return cnt(y)-cnt(x)||y.created-x.created});
 else a.sort(function(x,y){return y.created-x.created});return a}
var SORTS=[['added','Last added'],['name','Name A to Z'],['count','Most titles']];
function sortLabel(){return SORTS.filter(function(s){return s[0]===S.sort})[0][1]}
function inCols(n){return S.cols.filter(function(c){return c.tv.indexOf(n)>-1||c.mv.indexOf(n)>-1})}
function slug(s){return s.toLowerCase().replace(/[^a-z0-9]+/g,'-').replace(/^-|-$/g,'')}

function reset(){
 S={cols:clone(COLS0),sort:'added',screen:'cols',cur:'sun',tab:'tv',overlay:null,menuId:null,dlg:null,title:'Andor',prev:'cols',
  toast:'',undo:null,share:null,pick:null,flash:null,
  exp:{liked:true,later:true,disliked:true,sun:true,sci:true,fam:true,bin:true},hub:'normal',exported:false,
  fileKind:'full',file:'ok',imp:null,scroll:null,nothing:false};
}
function apply(st){
 reset();
 var a=st;
 if(a==='more')S.overlay='menu';
 if(a==='cols-empty'){S.cols=[]}
 if(a==='cols-sort')S.overlay='sort';
 if(a==='cols-name')S.sort='name';
 if(a==='cols-menu'){S.overlay='rowmenu';S.menuId='sun'}
 if(a==='cols-new'){S.overlay='dlg';S.dlg={mode:'create',name:''}}
 if(a==='cols-new-typed'){S.overlay='dlg';S.dlg={mode:'create',name:'Road trip'}}
 if(a==='cols-new-dup'){S.overlay='dlg';S.dlg={mode:'create',name:'sci-fi picks'}}
 if(a==='cols-rename'){S.overlay='dlg';S.dlg={mode:'rename',id:'sun',name:'Sunday night'}}
 if(a==='cols-delete'){S.overlay='dlg';S.dlg={mode:'delete',id:'sci'}}
 if(a==='cols-share'){S.overlay='exporting';S.share=shareInfo('all');setTimeout(function(){S.overlay='share';render()},900)}
 if(a==='cols-created'){S.cols.push({id:'road',name:'Road trip',created:6,tv:[],mv:[]});S.flash='road'}
 if(a.indexOf('det')===0){S.screen='det';S.cur='sun'}
 if(a==='det-movies')S.tab='mv';
 if(a==='det-empty'){S.cur='some'}
 if(a==='det-empty-section'){S.cur='bin';S.tab='mv'}
 if(a==='det-menu'){S.overlay='detmenu'}
 if(a==='det-picker'){S.overlay='picker';S.pick={sel:{Anora:1,Challengers:1},filter:'all',q:''}}
 if(a==='det-picker-search'){S.overlay='picker';S.pick={sel:{},filter:'all',q:'sil'}}
 if(a==='det-rename'){S.overlay='dlg';S.dlg={mode:'rename',id:'sun',name:'Sunday night'}}
 if(a==='det-delete'){S.overlay='dlg';S.dlg={mode:'delete',id:'sun'}}
 if(a==='det-share'){S.overlay='exporting';S.share=shareInfo('sun');setTimeout(function(){S.overlay='share';render()},900)}
 if(a==='det-removed'){var c=col('sun');S.undo={t:'rm',id:'sun',sect:'tv',name:'Silo',idx:2};c.tv.splice(2,1);S.toast='Silo removed from Sunday night'}
 if(a.indexOf('title')===0){S.screen='detail';S.title='Andor'}
 if(a==='title-add'){S.overlay='addto'}
 if(a==='title-in'){S.overlay='addto';col('sun').tv=['Andor','Slow Horses','Silo'];S.title='Andor'}
 if(a==='title-in-closed'){}
 if(a==='title-add-empty'){S.cols=[];S.overlay='addto'}
 if(a==='title-new'){S.overlay='dlg';S.dlg={mode:'create',name:'',addTitle:'Andor'}}
 if(a==='title-new-typed'){S.overlay='dlg';S.dlg={mode:'create',name:'Spy nights',addTitle:'Andor'}}
 if(a==='title-in-closed'){S.title='Andor'}
 if(a==='title-none'||a==='title-add'||a==='title-add-empty'||a==='title-new'||a==='title-new-typed'){/* Andor not in any collection yet */ S.cols.forEach(function(c){c.tv=c.tv.filter(function(n){return n!=='Andor'})})}
 if(a.indexOf('hub')===0){S.screen='hub'}
 if(a==='hub-empty'){S.hub='empty';S.cols=[]}
 if(a==='hub-nocols'){S.cols=[];S.hub='nocols'}
 if(a==='hub-some'){S.exp.later=false;S.exp.fam=false;S.exp.bin=false}
 if(a==='hub-exporting'){S.overlay='exporting';S.share=shareInfo('hub');setTimeout(function(){S.overlay='share';render()},900)}
 if(a==='hub-share'){S.overlay='share';S.share=shareInfo('hub')}
 if(a==='hub-exported'){S.exported=true;S.toast='File created. Pick an app to send it.'}
 if(a.indexOf('import')===0){S.screen='hub';S.overlay='import';
  if(a==='import-one')S.fileKind='one';
  if(a==='import-nothing')S.nothing=true;
  resetImp();
  if(a==='import-replace'){S.imp.liked.mode='replace';S.imp.disliked.mode='replace';S.imp.disliked.open=false;S.imp['c-sun'].mode='replace'}
  if(a==='import-cols')S.scroll='bottom';
  if(a==='import-result'){S.imp['c-sun'].mode='replace';S.overlay='result'}
  if(a==='import-result-one'){S.fileKind='one';resetImp();S.overlay='result'}
 }
}
function entries(){return S.fileKind==='one'?FILE_ONE:FILE_FULL}
function edata(e){var d=clone(e);if(S.nothing){d.items=[];d.overlap=Math.max(d.overlap,2)}d.total=d.items.length+d.overlap;return d}
function resetImp(){S.imp={};entries().forEach(function(e){var d=edata(e);var sel={};d.items.forEach(function(_,i){sel[i]=1});
 S.imp[e.k]={on:true,mode:e.kind==='col'&&!e.exists?'create':'merge',sel:sel,open:false}})}
function selCount(o){return Object.keys(o).length}

/* ---------- navigation ---------- */
function nav(){
 var items=[['home','Home'],['like','Liked'],['later','Watch later'],['more','More']];
 var out=items.map(function(it){var sel=it[0]==='more'&&S.screen!=='detail';
  return '<button class="ni'+(sel?' sel':'')+'" data-act="more" aria-label="'+it[1]+'"><span class="pill">'+ic(it[0])+'</span>'+it[1]+'</button>'});
 if(rail){out.splice(3,0,'<div class="sp"></div>');return '<nav class="rail-nav">'+out.join('')+'</nav>'}
 return '<nav class="bottom-nav">'+out.join('')+'</nav>';
}

/* ---------- Collections page ---------- */
function mosaic(c){
 var names=c.tv.concat(c.mv).slice(0,4);
 if(!names.length)return '<div class="mosaic one"><i class="e" style="display:flex;align-items:center;justify-content:center;color:var(--muted)">'+ic('coll',28)+'</i></div>';
 var cells='';for(var i=0;i<4;i++){var n=names[i%names.length];cells+=names[i]?'<i style="background:'+grad(names[i])+'"></i>':'<i class="e"></i>'}
 return '<div class="mosaic">'+cells+'</div>';
}
function chips(c){var g=genresOf(c);if(!g.length)return '<div class="gchips"><span class="gchip more">No genres yet</span></div>';
 var s=g.slice(0,3).map(function(x){return '<span class="gchip">'+esc(x)+'</span>'}).join('');if(g.length>3)s+='<span class="gchip more">+'+(g.length-3)+'</span>';return '<div class="gchips">'+s+'</div>'}
function crow(c){
 var empty=cnt(c)===0;
 return '<div class="crow'+(S.flash===c.id?' flash':'')+'" data-id="'+c.id+'"><button class="cmain" data-act="open" data-id="'+c.id+'" aria-label="Open '+esc(c.name)+'">'+mosaic(c)+'<div class="ctext"><b>'+esc(c.name)+'</b><span class="cn">'+countsText(c)+'</span>'+chips(c)+'</div></button>'
  +'<div class="cact"><button class="iconbtn'+(empty?' dim':'')+'" data-act="share1" data-id="'+c.id+'" aria-label="Share '+esc(c.name)+'"'+(empty?' aria-disabled="true"':'')+'>'+ic('share',22)+'</button><button class="iconbtn" data-act="rowmenu" data-id="'+c.id+'" aria-label="More actions for '+esc(c.name)+'">'+ic('dots',22)+'</button></div></div>';
}
function colsPage(){
 var any=S.cols.length>0;
 var top='<div class="topbar gut pad"><h1 style="padding-left:12px">Collections</h1>'+(any?'<button class="iconbtn" data-act="shareall" aria-label="Share all collections">'+ic('share')+'</button>':'')+'</div>';
 if(!any)return top+'<div class="scroll gut"><div class="emptyst"><div class="c">'+ic('coll')+'</div><h2>No collections yet</h2><p>Group titles into your own collections, like "Sunday night" or "Family movie night". Add any show or movie from its detail screen.</p><button class="btn primary" data-act="new">'+ic('add',20)+'Create collection</button></div></div>';
 return top+'<div class="gut"><div class="toolbar"><span class="cnt">'+plural(S.cols.length,'collection')+'</span><button class="sortchip" data-act="sort" aria-label="Sort collections, now '+sortLabel()+'">'+ic('sort')+sortLabel()+ic('down')+'</button></div></div>'
  +'<div class="scroll gut"><div class="cgrid">'+sorted().map(crow).join('')+'</div><div class="padb"></div></div>'
  +'<button class="fab" data-act="new">'+ic('add',24)+'New collection</button>';
}

/* ---------- Collection details page ---------- */
function lcard(n,withRm){
 var t=T[n]||['Movie','','','','','',''];var tv=t[0]==='TV';
 var meta=tv?[t[3]||'Unknown service',t[2],t[1]].join(' - '):['Movie',t[2],t[1]].join(' - ');
 return '<div class="lcard2" data-t="'+esc(n)+'"><button class="lm" data-act="title" data-n="'+esc(n)+'">'+th(n,'pst')+'<div style="min-width:0"><b>'+esc(n)+'</b><div class="meta">'+esc(meta)+'</div>'+(tv?'<div class="ep '+t[5]+'">'+esc(t[4])+'</div>':'')+'</div></button><button class="iconbtn rm" data-act="rm" data-n="'+esc(n)+'" aria-label="Remove '+esc(n)+' from collection">'+ic('close',22)+'</button></div>';
}
function seg(){var c=col(S.cur);
 return '<div class="seg" role="radiogroup"><button class="'+(S.tab==='tv'?'sel':'')+'" data-act="tab" data-m="tv">TV Shows ('+c.tv.length+')</button><button class="'+(S.tab==='mv'?'sel':'')+'" data-act="tab" data-m="mv">Movies ('+c.mv.length+')</button></div>';
}
function detPage(){
 var c=col(S.cur);
 var top='<div class="topbar gut pad"><button class="iconbtn" data-act="back" aria-label="Back">'+ic('back')+'</button><h1>'+esc(c.name)+'</h1>'+(expanded?'<div style="width:300px;flex:none">'+seg()+'</div>':'')
  +'<button class="iconbtn'+(cnt(c)===0?' dim':'')+'" data-act="share1" data-id="'+c.id+'" aria-label="Share collection">'+ic('share')+'</button><button class="iconbtn" data-act="detmenu" aria-label="More actions">'+ic('dots')+'</button></div>';
 var info='<div class="hdrinfo"><div class="cn">'+countsText(c)+'</div>'+(genresOf(c).length?chips(c).replace('max-height:44px',''):'')+'</div>';
 var list=S.tab==='tv'?c.tv:c.mv;var body;
 if(cnt(c)===0)body='<div class="emptyst"><div class="c">'+ic('coll')+'</div><h2>This collection is empty</h2><p>Add shows and movies you have liked or saved for later, or search for any title.</p><button class="btn primary" data-act="add">'+ic('add',20)+'Add titles</button></div>';
 else if(!list.length)body='<div class="emptyst" style="padding-top:24px"><h2>No '+(S.tab==='tv'?'TV shows':'movies')+' in this collection</h2><p>'+(S.tab==='tv'?'TV shows':'Movies')+' you add will be listed here.</p><button class="btn sec" data-act="add">'+ic('add',20)+'Add titles</button></div>';
 else body='<div class="lgrid">'+list.map(function(n){return lcard(n)}).join('')+'</div>';
 return top+'<div class="scroll gut">'+(cnt(c)?info:'')+(cnt(c)&&!expanded?'<div style="padding-bottom:12px;max-width:420px">'+seg()+'</div>':'')+(cnt(c)&&expanded?'<div style="height:4px"></div>':'')+body+'<div class="padb"></div></div>'
  +(cnt(c)?'<button class="fab" data-act="add">'+ic('add',24)+'Add titles</button>':'');
}

/* ---------- Title detail (only the new entry point is the point of this mock) ---------- */
function detail(){
 var n=S.title,t=T[n],ins=inCols(n),on=ins.length>0;
 var label=on?(ins.length===1?'In '+esc(ins[0].name):'In '+ins.length+' collections'):'Add to collection';
 var btns='<div class="acts"><button class="pb">'+ic('like')+'Like</button><button class="pb flip">'+ic('like')+'Dislike</button><button class="pb">'+ic('later')+'Watch later</button><button class="pb coll'+(on?' on':'')+' ring" data-act="addto" aria-haspopup="dialog" style="max-width:100%"><span style="display:flex">'+ic('coll')+'</span><span style="overflow:hidden;text-overflow:ellipsis;white-space:nowrap">'+label+'</span></button></div>';
 var ov='<div class="ov">Cassian Andor, a thief on a desperate path, is drawn into the fledgling rebellion against the Empire. A spy thriller set in the Star Wars galaxy, told across two seasons.</div>';
 var meta='<div class="metaline"><span>'+t[1]+'</span><span>-</span><span>'+t[3]+'</span><span class="tag">'+t[2]+'</span></div>';
 var poster='<div class="pp" style="background:'+grad(n)+'"></div>';
 var back='<button class="iconbtn" data-act="back" aria-label="Back" style="position:absolute;left:4px;top:4px;z-index:3;background:#0b0d1299">'+ic('back')+'</button>';
 var id='<div><div class="sub" style="color:var(--accent2);font-weight:700;letter-spacing:1px;text-transform:uppercase;font-size:11px">TV show</div><h2>'+n+'</h2>'+meta+'</div>';
 if(phoneLand){
  return back+'<div class="pane"><div class="l" style="padding-top:56px;width:52%"><div style="display:flex;gap:12px;align-items:flex-end"><div class="pp" style="width:84px;aspect-ratio:2/3;border-radius:10px;flex:none;background:'+grad(n)+'"></div>'+id.replace('26px','22px')+'</div>'+btns.replace('class="acts"','class="acts" style="display:grid;grid-template-columns:1fr 1fr"')+'</div><div class="r"><b style="font-size:17px">Overview</b><div class="ov" style="margin-top:8px">'+ov.replace(/<\/?div[^>]*>/g,'')+'</div></div></div>';
 }
 return back+'<div class="scroll"><div class="hero"><div class="bd" style="background:'+grad(n)+'"></div><div class="scr"></div><div class="hin" style="padding-top:64px">'+poster+id+'</div></div><div class="gut pagewrap" style="display:flex;flex-direction:column;gap:16px;padding-bottom:24px">'+btns+'<div class="callout">New: <b>Add to collection</b> sits with Like, Dislike and Watch later. It opens a sheet to tick the collections this title belongs to. The button shows where the title already is.</div><b style="font-size:17px">Overview</b>'+ov+'</div></div>';
}

/* ---------- More menu ---------- */
function bgfake(){
 return '<div class="topbar gut"><h1>Home</h1></div><div class="bgfake">'+['Top','Your picks'].map(function(t){return '<div><b>'+t+'</b><div class="row" style="margin-top:8px;overflow:hidden">'+['Andor','Dune','Silo','Heat','Anora','Arrival'].map(function(s){return th(s,'p')}).join('')+'</div></div>'}).join('')+'</div>';
}
function menu(){
 function item(i,t,s,act){return '<button class="menuitem" data-act="'+act+'"><div class="ico">'+ic(i)+'</div><div><b>'+t+'</b><span class="s">'+s+'</span></div><span class="chev">'+ic('chev')+'</span></button>'}
 var items=item('thumbdown','Disliked','6 titles','close')+item('coll','Collections',S.cols.length?plural(S.cols.length,'collection'):'None yet','go-cols')+item('swap','Export and import','Lists and collections','go-hub');
 if(rail)return '<div class="scrim" data-act="close"></div><div class="sheet pop" style="left:88px;bottom:12px"><div class="shead" style="padding:4px 20px;border-bottom:1px solid var(--outline)"><h2 style="font-size:16px">More</h2></div><div style="padding:8px" role="menu" aria-label="More">'+items+'</div></div>';
 return '<div class="scrim" data-act="close"></div><div class="sheet bottom"><div class="handle"></div><div class="shead" style="border-bottom:1px solid var(--outline)"><h2>More</h2></div><div style="padding:8px 8px 16px">'+items+'</div></div>';
}
function kindOf(){return phoneLand?'full':(rail?'dialog':'bottom')}
function sheetOpen(title,bodyHtml,foot,tall){
 var kind=kindOf();var style=kind==='bottom'?'height:'+(tall||'92%'):(kind==='dialog'?'height:'+(tall==='auto'?'auto':'86%')+';width:min(560px,92%)':'');
 return '<div class="scrim" data-act="close"></div><div class="sheet '+kind+'" style="'+style+'" role="dialog" aria-label="'+esc(title)+'">'+(kind==='bottom'?'<div class="handle"></div>':'')+'<div class="shead"><h2>'+title+'</h2><button class="iconbtn" data-act="close" aria-label="Close">'+ic('close')+'</button></div>'+bodyHtml+foot+'</div>';
}

/* ---------- popups and dialogs ---------- */
function sortMenu(){
 return '<div class="scrim" data-act="close" style="background:transparent"></div><div class="pm" id="pm" data-anchor="sort" role="menu" aria-label="Sort collections"><div class="cap">Sort by</div>'+SORTS.map(function(s){return '<button role="menuitemradio" aria-checked="'+(S.sort===s[0])+'" data-act="setsort" data-m="'+s[0]+'">'+s[1]+'<span class="rad'+(S.sort===s[0]?' on':'')+'"></span></button>'}).join('')+'<div class="sub" style="padding:6px 16px 8px;max-width:230px">Your choice is remembered.</div></div>';
}
function rowMenu(){
 return '<div class="scrim" data-act="close" style="background:transparent"></div><div class="pm" id="pm" data-anchor="row" role="menu"><button data-act="rename" data-id="'+S.menuId+'">'+ic('edit')+'Rename</button><button data-act="share1" data-id="'+S.menuId+'">'+ic('share')+'Share</button><button class="dng" data-act="del" data-id="'+S.menuId+'">'+ic('del')+'Delete</button></div>';
}
function detMenu(){
 return '<div class="scrim" data-act="close" style="background:transparent"></div><div class="pm" id="pm" data-anchor="detmenu" role="menu"><button data-act="rename" data-id="'+S.cur+'">'+ic('edit')+'Rename</button><button data-act="del" data-id="'+S.cur+'" class="dng">'+ic('del')+'Delete collection</button></div>';
}
function nameError(){
 var d=S.dlg,v=d.name.trim();if(!v)return '';
 var clash=S.cols.some(function(c){return c.name.toLowerCase()===v.toLowerCase()&&c.id!==d.id});
 return clash?'You already have a collection called "'+esc(S.cols.filter(function(c){return c.name.toLowerCase()===v.toLowerCase()})[0].name)+'".':'';
}
function dialog(){
 var d=S.dlg;
 if(d.mode==='delete'){var c=col(d.id);
  return '<div class="scrim" data-act="close"></div><div class="dlg" role="alertdialog" aria-label="Delete collection"><div style="width:48px;height:48px;border-radius:50%;background:#3a2024;color:var(--red);display:flex;align-items:center;justify-content:center">'+ic('del')+'</div><h2>Delete "'+esc(c.name)+'"?</h2><p>The collection is removed'+(cnt(c)?' ('+plural(cnt(c),'title')+')':'')+'. The titles themselves stay in Liked, Watch later and everywhere else. You can undo this right after.</p><div class="dact"><button class="btn text" data-act="close">Cancel</button><button class="btn dng" data-act="delok" data-id="'+c.id+'">Delete</button></div></div>';}
 var err=nameError(),v=d.name.trim(),ok=v&&!err&&!(d.mode==='rename'&&v===col(d.id).name);
 var title=d.mode==='create'?(d.addTitle?'New collection':'New collection'):'Rename collection';
 var sub=d.addTitle?'<p>"'+esc(d.addTitle)+'" will be added to it.</p>':'';
 return '<div class="scrim" data-act="close"></div><div class="dlg'+(phoneLand?' top':'')+'" role="dialog" aria-label="'+title+'"><h2>'+title+'</h2>'+sub+'<div class="field'+(err?' err':'')+'"><label for="nameinput">Name</label><input id="nameinput" maxlength="40" value="'+esc(d.name)+'" placeholder="For example Sunday night" autocomplete="off"></div><div class="fhelp"><span class="e">'+err+'</span><span>'+d.name.length+'/40</span></div><div class="dact"><button class="btn text" data-act="close">Cancel</button><button class="btn '+(ok?'primary':'off')+'" data-act="dlgok">'+(d.mode==='create'?'Create':'Save')+'</button></div></div>';
}

/* ---------- add titles picker (collection details) ---------- */
function pickList(){
 var c=col(S.cur),p=S.pick,q=p.q.trim().toLowerCase();
 var rows=CANDS.filter(function(n){var t=T[n];
  if(q&&n.toLowerCase().indexOf(q)<0)return false;
  if(p.filter==='liked'&&t[6]!=='Liked')return false;if(p.filter==='later'&&t[6]!=='Watch later')return false;return true});
 if(!rows.length)return '<div class="bigstate" style="padding:16px"><p>No saved title matches "'+esc(p.q)+'".</p><button class="btn sec" data-act="noop">'+ic('search',20)+'Search online</button><p style="font-size:12.5px">Online search needs Wi-Fi, like the main search.</p></div>';
 return '<div class="titles">'+rows.map(function(n){var t=T[n],has=c.tv.indexOf(n)>-1||c.mv.indexOf(n)>-1,on=!!p.sel[n];
  return '<button class="trow'+(has?' in':(on?'':' un'))+'" data-act="pt" data-n="'+esc(n)+'" role="checkbox" aria-checked="'+(has||on)+'" '+(has?'aria-disabled="true"':'')+'>'+th(n,'th')+'<div style="min-width:0"><b style="opacity:1">'+esc(n)+'</b><small>'+(t[0]==='TV'?'TV':'Movie')+' - '+t[1]+(t[6]?' <span class="src">'+t[6]+'</span>':'')+(has?' <span class="src">In this collection</span>':'')+'</small></div><span class="cb'+((has||on)?' on':'')+'">'+ic('check')+'</span></button>'}).join('')+'</div>';
}
function picker(){
 var p=S.pick,n=selCount(p.sel);
 var f=[['all','All saved'],['liked','Liked'],['later','Watch later']];
 var bodyH='<div class="sbody"><div class="srch">'+ic('search')+'<input id="pq" value="'+esc(p.q)+'" placeholder="Search saved titles" aria-label="Search titles"></div><div class="fchips" role="radiogroup">'+f.map(function(x){return '<button class="fchip'+(p.filter===x[0]?' sel':'')+'" data-act="pf" data-m="'+x[0]+'">'+x[1]+'</button>'}).join('')+'</div><div id="plist">'+pickList()+'</div></div>';
 var foot='<div class="sfoot"><button class="btn '+(n?'primary':'off')+'" data-act="padd">'+(n?'Add '+plural(n,'title'):'Select titles to add')+'</button></div>';
 return sheetOpen('Add to '+esc(col(S.cur).name),bodyH,foot);
}

/* ---------- add to collection sheet (title detail) ---------- */
function addTo(){
 var n=S.title;var rowsH='';
 var newRow='<button class="sumrow tick" data-act="addnew" style="background:#1b1840;border:1px dashed #4b4290"><span style="color:var(--accent);display:flex">'+ic('add',22)+'</span><div><b>New collection</b><small>Create one and add this title</small></div></button>';
 if(!S.cols.length)rowsH='<div class="note">'+ic('info',18)+'<span>You have no collections yet. Create your first one and "'+esc(n)+'" goes straight into it.</span></div>';
 else rowsH=sorted().map(function(c){var has=c.tv.indexOf(n)>-1||c.mv.indexOf(n)>-1;
  return '<button class="sumrow tick" data-act="atog" data-id="'+c.id+'" role="checkbox" aria-checked="'+has+'">'+mosaicMini(c)+'<div style="min-width:0"><b>'+esc(c.name)+'</b><small>'+countsText(c)+'</small></div><span class="cb'+(has?' on':'')+'" style="margin-left:auto">'+ic('check')+'</span></button>'}).join('');
 var bodyH='<div class="sbody"><div class="sub" style="margin-top:-4px">'+esc(n)+' can be in several collections. Changes apply right away.</div>'+newRow+rowsH+'</div>';
 var foot='<div class="sfoot"><button class="btn primary" data-act="close">Done</button></div>';
 return sheetOpen('Add to collection',bodyH,foot,S.cols.length>3?'92%':'72%');
}
function mosaicMini(c){var names=c.tv.concat(c.mv);return names.length?'<div style="width:36px;height:36px;border-radius:8px;flex:none;background:'+grad(names[0])+'"></div>':'<div style="width:36px;height:36px;border-radius:8px;flex:none;background:var(--hi);display:flex;align-items:center;justify-content:center;color:var(--muted)">'+ic('coll',18)+'</div>'}

/* ---------- share (quick share and main export) ---------- */
var DATE='2026-11-07';
function shareInfo(w){
 if(w==='all')return {file:'tv-guide-collections-'+DATE+'.json',desc:plural(S.cols.filter(function(c){return cnt(c)}).length,'collection')+' - '+plural(S.cols.reduce(function(a,c){return a+cnt(c)},0),'title')};
 if(w==='hub')return {file:'tv-guide-export-'+DATE+'.json',desc:expSummary()};
 var c=col(w);return {file:'tv-guide-collection-'+slug(c.name)+'-'+DATE+'.json',desc:'1 collection - '+plural(cnt(c),'title')};
}
function share(){
 var sh=S.share||shareInfo('sun');
 var apps=[['Telegram','#2AABEE','T'],['WhatsApp','#25D366','W'],['Gmail','#EA4335','M'],['Drive','#1FA463','D'],['Messages','#5B7CFA','S'],['Bluetooth','#3b82f6','B'],['Save to device','#6b7280','↓'],['Copy','#6b7280','C']];
 return '<div class="scrim" data-act="close"></div><div class="sheet bottom share" style="'+(rail?'left:50%;right:auto;transform:translateX(-50%);width:min(480px,100%)':'')+'"><div class="handle" style="background:#444"></div>'
  +'<div style="padding:8px 20px 12px;display:flex;gap:12px;align-items:center"><div style="width:44px;height:44px;border-radius:10px;background:#2a2d36;display:flex;align-items:center;justify-content:center;color:#8ab4ff">'+ic('file')+'</div><div style="min-width:0"><b style="font-size:14px;word-break:break-all">'+sh.file+'</b><div style="font-size:12px;color:#9aa0ac">TV Guide - '+sh.desc+'</div></div></div>'
  +'<div class="apps">'+apps.map(function(a){return '<button class="app1" data-act="sent"><span class="logo" style="background:'+a[1]+'">'+a[2]+'</span>'+a[0]+'</button>'}).join('')+'</div>'
  +'<div class="syslabel">Android share sheet - system UI, shown for context only</div></div>';
}

/* ---------- Export and import page ---------- */
function expSel(){var l=0,c=0;['liked','later','disliked'].forEach(function(k){if(S.exp[k]&&!(S.hub==='empty'))l++});
 S.cols.forEach(function(x){if(S.exp[x.id]&&cnt(x))c++});return {l:l,c:c}}
function expSummary(){var s=expSel(),p=[];if(s.l)p.push(plural(s.l,'list'));if(s.c)p.push(plural(s.c,'collection'));return p.join(' and ')}
function listRow(k,name,icon,n){
 if(S.hub==='empty')return '<div class="sumrow empty">'+ic(icon,20)+'<div><b>'+name+'</b><small>Empty - nothing to export</small></div></div>';
 var on=!!S.exp[k];
 return '<button class="sumrow tick" data-act="etog" data-k="'+k+'" role="checkbox" aria-checked="'+on+'">'+ic(icon,20)+'<div><b>'+name+'</b><small>'+plural(n,'title')+'</small></div><span class="cb'+(on?' on':'')+'" style="margin-left:auto">'+ic('check')+'</span></button>';
}
function colRow(c){
 if(!cnt(c))return '<div class="sumrow empty">'+ic('coll',20)+'<div><b>'+esc(c.name)+'</b><small>Empty - nothing to export</small></div></div>';
 var on=!!S.exp[c.id];
 return '<button class="sumrow tick" data-act="etog" data-k="'+c.id+'" role="checkbox" aria-checked="'+on+'">'+ic('coll',20)+'<div style="min-width:0"><b>'+esc(c.name)+'</b><small>'+countsText(c)+'</small></div><span class="cb'+(on?' on':'')+'" style="margin-left:auto">'+ic('check')+'</span></button>';
}
function tri(n,total){return n===0?'':(n===total?' on':' on part')}
function parentRow(colsAll){
 if(!colsAll.length)return '<div class="sumrow empty">'+ic('coll',20)+'<div><b>Collections</b><small>All collections are empty</small></div></div>';
 var n=colsAll.filter(function(c){return S.exp[c.id]}).length,t=colsAll.length;
 var st=n===0?'false':(n===t?'true':'mixed');
 return '<button class="sumrow tick" data-act="ecols" role="checkbox" aria-checked="'+st+'">'+ic('coll',20)+'<div><b>Collections</b><small>'+(n===t?'All '+plural(t,'collection'):n+' of '+t+' selected')+'</small></div><span class="cb'+tri(n,t)+'" style="margin-left:auto">'+(n===t||n===0?ic('check'):'<svg viewBox="0 0 24 24"><path d="M5 11h14v2H5z"/></svg>')+'</span></button>';
}
function hub(){
 var sel=expSel(),none=S.hub==='empty',total=sel.l+sel.c;
 var imp='<div class="card"><div class="chead"><div class="ico b">'+ic('folder')+'</div><div><h2>Import</h2><div class="sub">Open a file someone sent you. It can hold lists, collections or both. You choose what to import before anything changes.</div></div></div><button class="btn sec" data-act="pick">'+ic('file',20)+'Choose file</button></div>';
 var colsAll=S.cols.filter(function(c){return cnt(c)}),allOn=colsAll.every(function(c){return S.exp[c.id]});
 var exp='<div class="card"><div class="chead"><div class="ico">'+ic('share')+'</div><div><h2>Export</h2><div class="sub">'+(none?'Create a file with your lists and collections.':'Everything is selected. Untick what you want to leave out.')+'</div></div></div>'
  +'<div class="sect">Lists</div>'+listRow('liked','Liked','like',MINE.liked)+listRow('later','Watch later','later',MINE.later)+listRow('disliked','Disliked','thumbdown',MINE.disliked)
  +'<div class="sect">Collections</div>'
  +(S.cols.length?parentRow(colsAll)+'<div class="nest">'+sorted().map(colRow).join('')+'</div>':'<div class="sumrow empty">'+ic('coll',20)+'<div><b>No collections yet</b><small>Create them from the More menu</small></div></div>');
 if(none)exp+='<div class="box info">'+ic('info')+'<div>Nothing to export yet. Like a title, add one to Watch later or create a collection first.</div></div>';
 var off=none||total===0;
 var label=none?'Export and share':(total===0?'Select something to export':'Export and share');
 exp+=(!off?'<div class="sub" style="text-align:center">'+expSummary()+' selected</div>':'')+'<button class="btn '+(off?'off':'primary')+'" data-act="export">'+(off?'':ic('share',20))+label+'</button>';
 if(S.exported)exp+='<div class="note">'+ic('check',18)+'<span>Last export: today 14:32 - '+expSummary()+'</span></div>';
 else if(!off)exp+='<div class="note">'+ic('info',18)+'<span>Opens the Android share sheet. Nothing is sent until you pick an app. To send just one collection, use its Share button on the Collections page.</span></div>';
 exp+='</div>';
 return '<div class="topbar gut"><h1>Export and import</h1></div><div class="scroll gut"><div class="cards">'+imp+exp+'</div></div>';
}

/* ---------- Import sheet ---------- */
function totals(){var add=0,rem=0,on=0,created=0;
 entries().forEach(function(e){var c=S.imp[e.k],d=edata(e);if(!c.on||d.total===0)return;on++;
  if(c.mode==='replace'){add+=d.items.length;rem+=d.mine-d.overlap}else{var n=selCount(c.sel);add+=n;if(c.mode==='create'&&n)created++}});
 return {add:add,rem:rem,on:on,created:created}}
function entryCard(e){
 var c=S.imp[e.k],d=edata(e),dis=d.total===0,isNew=e.kind==='col'&&!e.exists;
 var sub=dis?'Empty in this file':plural(d.total,'title')+' in file';
 var badge=e.kind==='col'?(isNew?'<span class="badge new">New</span>':'<span class="badge ex">On this phone</span>'):'';
 var h='<div class="lcard'+(c.on&&!dis?' on':'')+(dis?' dis':'')+'"><button class="lhead" data-act="tog" data-k="'+e.k+'" '+(dis?'disabled':'')+' role="switch" aria-checked="'+(c.on&&!dis)+'"><span style="display:flex;color:var(--muted)">'+ic(e.icon,22)+'</span><div><b>'+esc(e.name)+badge+'</b><small>'+sub+'</small></div><span class="sw'+(c.on&&!dis?' on':'')+'"></span></button>';
 if(c.on&&!dis){
  var add=d.items.length,rem=d.mine-d.overlap,n=selCount(c.sel);
  h+='<div class="lbody">';
  if(!isNew)h+='<div class="seg" role="radiogroup"><button class="'+(c.mode==='merge'?'sel':'')+'" data-act="mode" data-k="'+e.k+'" data-m="merge">'+(c.mode==='merge'?ic('check',18):'')+'Merge</button><button class="'+(c.mode==='replace'?'sel rep':'')+'" data-act="mode" data-k="'+e.k+'" data-m="replace">'+(c.mode==='replace'?ic('check',18):'')+'Replace</button></div>';
  else h+='<div class="expl">This collection is not on your phone yet. It will be created with the titles you tick.</div>';
  if(c.mode==='replace'){
   h+='<div class="expl">'+(e.kind==='col'?'The collection':'Your '+esc(e.name)+' list')+' becomes exactly what is in the file.</div><div class="deltas"><span class="chip minus">'+plural(rem,'title')+' removed</span><span class="chip same">'+plural(d.overlap,'title')+' kept</span><span class="chip plus">'+add+' added</span></div>';
   if(rem>0)h+='<div class="box amber">'+ic('warn')+'<div>'+plural(rem,'title')+' you have now but that are not in the file will be removed from '+(e.kind==='col'?'"'+esc(e.name)+'"':esc(e.name))+'. '+(e.kind==='col'?'The titles stay in your other lists.':'')+' You can undo this right after.</div></div>';
  }else if(add===0){
   h+='<div class="box info">'+ic('info')+'<div><b>Nothing new.</b> All '+d.overlap+' titles are already in '+(e.kind==='col'?'"'+esc(e.name)+'"':'your '+esc(e.name)+' list')+'. Nothing will be added.</div></div>';
  }else{
   h+='<div class="deltas"><span class="chip plus">'+n+' of '+add+' new ticked</span>'+(d.overlap?'<span class="chip same">'+d.overlap+' already there</span>':'')+'</div>';
  }
  if(e.clash&&!S.nothing)h+='<div class="box amber">'+ic('warn')+'<div>'+e.clash.t+'</div></div>';
  if(c.mode!=='replace'&&add>0){
   h+='<div class="selbar"><span class="c">Choose titles ('+n+' of '+add+')</span><button class="iconbtn" style="width:40px;height:40px" data-act="fold" data-k="'+e.k+'" aria-label="'+(c.open?'Hide':'Show')+' titles"><span style="display:flex;transform:rotate('+(c.open?-90:90)+'deg)">'+ic('chev')+'</span></button></div>';
   if(c.open)h+='<div class="selbtns"><button class="btn sec sm'+(n===add?' dim':'')+'" data-act="all" data-k="'+e.k+'">Select all</button><button class="btn sec sm'+(n===0?' dim':'')+'" data-act="none" data-k="'+e.k+'">Select none</button></div><div class="titles">'+d.items.map(function(t,i){var on=!!c.sel[i];return '<button class="trow'+(on?'':' un')+'" data-act="t" data-k="'+e.k+'" data-i="'+i+'" role="checkbox" aria-checked="'+on+'">'+th(t[0],'th')+'<div style="min-width:0"><b>'+esc(t[0])+'</b><small>'+t[1]+' - '+t[2]+'</small></div><span class="cb'+(on?' on':'')+'">'+ic('check')+'</span></button>'}).join('')+'</div>';
  }
  h+='</div>';
 }
 return h+'</div>';
}
function colsParent(cols){
 var avail=cols.filter(function(e){return edata(e).total>0}),n=avail.filter(function(e){return S.imp[e.k].on}).length,t=avail.length;
 var st=n===0?'false':(n===t?'true':'mixed'),open=S.colsOpen!==false;
 var sub=n===t?plural(t,'collection')+' in file':n+' of '+t+' collections selected';
 var head='<div class="lcard parent'+(n?' on':'')+'"><div class="lhead" style="cursor:default"><button class="swwrap" data-act="ptog" role="switch" aria-checked="'+st+'" aria-label="Collections, switch all" style="display:flex;align-items:center;gap:12px;flex:1;text-align:left;min-width:0"><span style="display:flex;color:var(--muted)">'+ic('coll',22)+'</span><div><b>Collections</b><small>'+sub+'</small></div><span class="sw'+(n===t&&t?' on':(n?' on part':''))+'"></span></button><button class="iconbtn" style="width:40px;height:40px;margin-right:-6px" data-act="pfold" aria-label="'+(open?'Hide':'Show')+' collections"><span style="display:flex;transform:rotate('+(open?-90:90)+'deg)">'+ic('chev')+'</span></button></div>';
 if(open)head+='<div class="lbody nestin">'+cols.map(entryCard).join('')+'</div>';
 return head+'</div>';
}
function importBody(){
 var es=entries(),lists=es.filter(function(e){return e.kind==='list'}),cols=es.filter(function(e){return e.kind==='col'});
 var total=es.reduce(function(a,e){return a+edata(e).total},0);
 var info=S.fileKind==='one'?'tv-guide-collection-sunday-night-2026-11-07.json':'tv-guide-export-2026-11-06.json';
 var h='<div class="file">'+ic('file')+'<div><b>'+info+'</b><small>Exported 6 Nov 2026 - '+(S.fileKind==='one'?'1 collection':plural(lists.length,'list')+' and '+plural(cols.length,'collection'))+'</small></div></div><div class="expl">Switch off anything you do not want. For the rest choose Merge or Replace.</div>';
 if(lists.length)h+='<div class="sect">Lists</div>'+lists.map(entryCard).join('');
 if(cols.length)h+=colsParent(cols);
 return h;
}
function importFoot(){
 var t=totals(),label,cls='primary',summary='';
 if(t.on===0){label='Choose at least one item';cls='off'}
 else if(t.add===0&&t.rem===0){label='Nothing to import';cls='off';summary=S.nothing?'Every title in this file is already on this phone.':'No titles selected.'}
 else{var p=[];if(t.add)p.push('add '+plural(t.add,'title'));if(t.rem)p.push('remove '+plural(t.rem,'title'));if(t.created)p.push('create '+plural(t.created,'collection'));
  summary='This will '+p.join(', ').replace(/, ([^,]*)$/,' and $1')+'.';label=t.rem?'Import and remove '+t.rem:'Import '+plural(t.add,'title');if(t.rem)cls='warn'}
 return '<div class="sfoot">'+(summary?'<div class="sub" style="text-align:center">'+summary+'</div>':'')+'<button class="btn '+cls+'" data-act="do">'+label+'</button></div>';
}
function importSheet(){
 var kind=kindOf();var style=kind==='bottom'?'height:92%':(kind==='dialog'?'height:'+(expanded?'86%':'88%'):'');
 return '<div class="scrim" data-act="close"></div><div class="sheet '+kind+'" style="'+style+'">'+(kind==='bottom'?'<div class="handle"></div>':'')+'<div class="shead"><h2>Import</h2><button class="iconbtn" data-act="close" aria-label="Close">'+ic('close')+'</button></div><div class="sbody" id="sbody">'+importBody()+'</div>'+importFoot()+'</div>';
}
function resultSheet(){
 function line(e,ind){var c=S.imp[e.k],d=edata(e);if(!c.on||d.total===0)return '';
  var txt=c.mode==='replace'?'Replaced: '+plural(d.mine-d.overlap,'title')+' removed, '+d.items.length+' added':(c.mode==='create'?'Created with '+plural(selCount(c.sel),'title'):plural(selCount(c.sel),'title')+' added');
  return '<div class="resline"'+(ind?' style="margin-left:16px;width:calc(100% - 16px)"':'')+'>'+ic(e.icon,22)+'<div><b>'+esc(e.name)+'</b><small>'+txt+'</small></div></div>'}
 var es=entries(),lines=es.filter(function(e){return e.kind==='list'}).map(function(e){return line(e)}).join('');
 var cs=es.filter(function(e){return e.kind==='col'&&S.imp[e.k].on&&edata(e).total>0});
 if(cs.length){var made=cs.filter(function(e){return !e.exists}).length;
  lines+='<div class="resline">'+ic('coll',22)+'<div><b>Collections</b><small>'+plural(cs.length,'collection')+' imported'+(made?', '+made+' created':'')+'</small></div></div>'+cs.map(function(e){return line(e,true)}).join('')}
 var kind=kindOf();var style=kind==='bottom'?'height:auto;max-height:92%':'';
 return '<div class="scrim"></div><div class="sheet '+kind+'" style="'+style+'">'+(kind==='bottom'?'<div class="handle"></div>':'')+'<div class="sbody" style="padding-top:12px"><div class="bigstate" style="padding:8px"><div class="circle ok">'+ic('check')+'</div><h3>Import complete</h3><p>Your lists and collections are updated. Liked shows will get new-episode alerts.</p></div>'+lines+'</div><div class="sfoot"><div class="btnrow"><button class="btn sec" data-act="undo">Undo import</button><button class="btn primary" data-act="done">Done</button></div></div></div>';
}

/* ---------- render ---------- */
var view=document.getElementById('view');
function render(){
 var main;
 if(S.overlay==='menu')main=bgfake();
 else if(S.screen==='cols')main=colsPage();
 else if(S.screen==='det')main=detPage();
 else if(S.screen==='detail')main=detail();
 else main=hub();
 var ov='';
 var o=S.overlay;
 if(o==='menu')ov=menu();else if(o==='sort')ov=sortMenu();else if(o==='rowmenu')ov=rowMenu();else if(o==='detmenu')ov=detMenu();
 else if(o==='dlg')ov=dialog();else if(o==='picker')ov=picker();else if(o==='addto')ov=addTo();
 else if(o==='share')ov=share();else if(o==='import')ov=importSheet();else if(o==='result')ov=resultSheet();
 else if(o==='exporting')ov='<div class="scrim"></div><div class="sheet dialog" style="width:min(300px,86%)"><div class="progress"></div><div class="bigstate"><h3>Creating file...</h3><p>Collecting your titles</p></div></div>';
 view.className='app'+(rail?' rail':'')+(wide?' wide':'')+(expanded?' expanded':'');
 var showNav=S.screen!=='detail';
 var toastBottom=S.screen==='detail'?'bottom:20px':'';
 view.innerHTML=(rail&&showNav?nav():'')+'<div class="main">'+main+'</div>'+(!rail&&showNav?nav():'')+ov+'<div class="toast'+(S.toast?' show':'')+'" style="'+toastBottom+'"><span>'+S.toast+'</span>'+(S.undo?'<button data-act="undotoast">Undo</button>':'')+'</div>';
 var pm=document.getElementById('pm');
 if(pm)place(pm);
 var ni=document.getElementById('nameinput');if(ni&&S.focusName){ni.focus();var l=ni.value.length;ni.setSelectionRange(l,l)}
 if(S.scroll==='bottom'){var sb=document.getElementById('sbody');if(sb)sb.scrollTop=sb.scrollHeight}
}
function place(pm){
 var a=pm.dataset.anchor,btn=null,vr=view.getBoundingClientRect(),sc=vr.width/view.offsetWidth;
 if(a==='sort')btn=view.querySelector('.sortchip');
 else if(a==='row')btn=view.querySelector('[data-act=rowmenu][data-id="'+S.menuId+'"]');
 else if(a==='detmenu')btn=view.querySelector('[data-act=detmenu]');
 if(!btn)return;var br=btn.getBoundingClientRect();
 var right=(vr.right-br.right)/sc,top=(br.bottom-vr.top)/sc;
 pm.style.right=Math.max(8,right)+'px';pm.style.top=(top+2)+'px';
 var mh=pm.offsetHeight;if(top+mh>view.offsetHeight-8)pm.style.top=Math.max(8,(br.top-vr.top)/sc-mh-2)+'px';
}
var tm;
function toast(msg,undo){S.toast=msg;S.undo=undo||null;render();clearTimeout(tm);tm=setTimeout(function(){S.toast='';S.undo=null;render()},4000)}
function startShare(w){var c=w==='all'||w==='hub'?null:col(w);
 if(c&&cnt(c)===0){S.overlay=null;toast('Nothing to share: this collection is empty');return}
 S.share=shareInfo(w);S.overlay='exporting';render();setTimeout(function(){S.overlay='share';render()},900)}
function addTitle(id,n){var c=col(id),t=T[n];if(t[0]==='TV'){if(c.tv.indexOf(n)<0)c.tv.push(n)}else if(c.mv.indexOf(n)<0)c.mv.push(n)}
function removeTitle(id,n){var c=col(id);c.tv=c.tv.filter(function(x){return x!==n});c.mv=c.mv.filter(function(x){return x!==n})}

document.addEventListener('input',function(e){
 if(e.target.id==='nameinput'){S.dlg.name=e.target.value;S.focusName=true;render()}
 else if(e.target.id==='pq'){S.pick.q=e.target.value;var l=document.getElementById('plist');if(l)l.innerHTML=pickList()}
});
document.addEventListener('click',function(e){
 var b=e.target.closest('[data-act]');if(!b)return;
 var a=b.dataset.act,k=b.dataset.k,id=b.dataset.id;
 var sb=document.getElementById('sbody')||view.querySelector('.sbody'),top=sb?sb.scrollTop:0;
 S.focusName=false;S.scroll=null;
 if(a==='more')S.overlay='menu';
 else if(a==='close'){S.overlay=null;S.dlg=null}
 else if(a==='go-cols'){S.overlay=null;S.screen='cols'}
 else if(a==='go-hub'){S.overlay=null;S.screen='hub'}
 else if(a==='open'){S.cur=id;S.tab=col(id).tv.length||!col(id).mv.length?'tv':'mv';S.screen='det'}
 else if(a==='back'){if(S.screen==='detail'){S.screen=S.prev==='det'?'det':'cols'}else S.screen='cols'}
 else if(a==='tab')S.tab=b.dataset.m;
 else if(a==='sort')S.overlay='sort';
 else if(a==='setsort'){S.sort=b.dataset.m;S.overlay=null}
 else if(a==='rowmenu'){S.overlay='rowmenu';S.menuId=id}
 else if(a==='detmenu')S.overlay='detmenu';
 else if(a==='new'){S.overlay='dlg';S.dlg={mode:'create',name:''};S.focusName=true}
 else if(a==='rename'){S.overlay='dlg';S.dlg={mode:'rename',id:id,name:col(id).name};S.focusName=true}
 else if(a==='del'){S.overlay='dlg';S.dlg={mode:'delete',id:id}}
 else if(a==='dlgok'){var d=S.dlg,v=d.name.trim();if(!v||nameError()||(d.mode==='rename'&&v===col(d.id).name))return;
  if(d.mode==='rename'){col(d.id).name=v;S.overlay=null;S.dlg=null;toast('Renamed to "'+v+'"');return}
  var nid='n'+(NEWESTID++),mx=S.cols.reduce(function(m,c){return Math.max(m,c.created)},0);S.cols.push({id:nid,name:v,created:mx+1,tv:[],mv:[]});
  if(d.addTitle){addTitle(nid,d.addTitle);S.overlay='addto';S.dlg=null;toast('Added to "'+v+'"');return}
  S.overlay=null;S.dlg=null;S.cur=nid;S.tab='tv';S.screen='det';toast('Collection "'+v+'" created');return}
 else if(a==='delok'){var c=col(id),idx=S.cols.indexOf(c);S.undo={t:'del',c:clone(c),idx:idx};S.cols.splice(idx,1);S.overlay=null;S.dlg=null;S.screen='cols';toast('"'+c.name+'" deleted',S.undo);return}
 else if(a==='undotoast'){var u=S.undo;if(u&&u.t==='del'){S.cols.splice(u.idx,0,u.c);S.flash=u.c.id;S.toast='';S.undo=null;toast('"'+u.c.name+'" restored');return}
  if(u&&u.t==='rm'){var cc=col(u.id);cc[u.sect].splice(u.idx,0,u.name);S.toast='';S.undo=null;toast('"'+u.name+'" is back in '+cc.name);return}
  S.toast='';S.undo=null}
 else if(a==='share1'){startShare(id);return}
 else if(a==='shareall'){startShare('all');return}
 else if(a==='sent'){S.overlay=null;if(S.screen==='hub')S.exported=true}
 else if(a==='rm'){var n=b.dataset.n,c2=col(S.cur),sect=T[n][0]==='TV'?'tv':'mv';var ix=c2[sect].indexOf(n);
  var card=b.closest('.lcard2');if(card)card.classList.add('out');
  setTimeout(function(){c2[sect].splice(ix,1);S.undo={t:'rm',id:c2.id,sect:sect,name:n,idx:ix};toast(n+' removed from '+c2.name,S.undo)},200);return}
 else if(a==='title'){S.prev=S.screen;S.title=b.dataset.n;S.screen='detail'}
 else if(a==='add'){S.overlay='picker';S.pick={sel:{},filter:'all',q:''}}
 else if(a==='pf')S.pick.filter=b.dataset.m;
 else if(a==='pt'){var nm=b.dataset.n;if(S.pick.sel[nm])delete S.pick.sel[nm];else S.pick.sel[nm]=1}
 else if(a==='padd'){var names=Object.keys(S.pick.sel);if(!names.length)return;names.forEach(function(x){addTitle(S.cur,x)});S.overlay=null;toast(plural(names.length,'title')+' added to '+col(S.cur).name);return}
 else if(a==='addto')S.overlay='addto';
 else if(a==='atog'){var cl=col(id),has=inCols(S.title).indexOf(cl)>-1;if(has){removeTitle(id,S.title);render();toast('Removed from "'+cl.name+'"')}else{addTitle(id,S.title);render();toast('Added to "'+cl.name+'"')}
  var nsb0=view.querySelector('.sbody');if(nsb0)nsb0.scrollTop=top;return}
 else if(a==='addnew'){S.overlay='dlg';S.dlg={mode:'create',name:'',addTitle:S.title};S.focusName=true}
 else if(a==='etog')S.exp[k]=!S.exp[k];
 else if(a==='ecols'){var all=S.cols.filter(function(c){return cnt(c)});var allOn=all.every(function(c){return S.exp[c.id]});all.forEach(function(c){S.exp[c.id]=!allOn})}
 else if(a==='export'){var s=expSel();if(S.hub==='empty'||s.l+s.c===0)return;startShare('hub');return}
 else if(a==='pick'){S.overlay='import';S.file='ok';resetImp()}
 else if(a==='tog')S.imp[k].on=!S.imp[k].on;
 else if(a==='ptog'){var av=entries().filter(function(e){return e.kind==='col'&&edata(e).total>0});var allOn=av.every(function(e){return S.imp[e.k].on});av.forEach(function(e){S.imp[e.k].on=!allOn})}
 else if(a==='pfold')S.colsOpen=S.colsOpen===false;
 else if(a==='mode')S.imp[k].mode=b.dataset.m;
 else if(a==='all'){var dd=edata(entries().filter(function(e){return e.k===k})[0]);var o={};dd.items.forEach(function(_,i){o[i]=1});S.imp[k].sel=o}
 else if(a==='none')S.imp[k].sel={};
 else if(a==='fold')S.imp[k].open=!S.imp[k].open;
 else if(a==='t'){var i=b.dataset.i,sl=S.imp[k].sel;if(sl[i])delete sl[i];else sl[i]=1}
 else if(a==='do')S.overlay='result';
 else if(a==='undo'){S.overlay=null;toast('Import undone. Your lists and collections are as before.')}
 else if(a==='done'){S.overlay=null;S.undo=null;toast('Import finished')}
 else if(a==='noop'){}
 render();
 var nsb=view.querySelector('.sbody');if(nsb)nsb.scrollTop=top;
});
document.addEventListener('keydown',function(e){if(e.key==='Enter'&&e.target.id==='nameinput'){var b=view.querySelector('[data-act=dlgok]');if(b)b.click()}if(e.key==='Escape'){S.overlay=null;S.dlg=null;render()}});

/* ---------- viewer chrome ---------- */
var PAGES=[['small-phone-portrait','Small phone - portrait'],['small-phone-landscape','Small phone - landscape'],['large-phone-portrait','Large phone - portrait'],['large-phone-landscape','Large phone - landscape'],['tablet-portrait','Tablet - portrait'],['tablet-landscape','Tablet - landscape']];
var STATES=[
 ['More',[['more','Menu']]],
 ['Collections',[['cols','Page'],['cols-name','Sorted by name'],['cols-sort','Sort menu'],['cols-menu','Row menu'],['cols-new','New'],['cols-new-typed','New (typed)'],['cols-new-dup','Duplicate name'],['cols-rename','Rename'],['cols-delete','Delete'],['cols-share','Share all'],['cols-created','Just created'],['cols-empty','Empty']]],
 ['Details',[['det','TV Shows'],['det-movies','Movies'],['det-empty-section','Empty section'],['det-empty','Empty collection'],['det-menu','Menu'],['det-picker','Add titles'],['det-picker-search','Picker search'],['det-removed','Removed + Undo'],['det-share','Share']]],
 ['Title detail',[['title','In one collection'],['title-none','Not in any'],['title-add','Add sheet'],['title-add-empty','Add sheet, no collections'],['title-new','New collection'],['title-new-typed','New (typed)'],['title-in','Already in one']]],
 ['Export',[['hub','Page'],['hub-some','Some unticked'],['hub-nocols','No collections'],['hub-empty','Nothing at all'],['hub-share','Share sheet'],['hub-exported','After sharing']]],
 ['Import',[['import','Merge (default)'],['import-replace','Replace'],['import-cols','Collections'],['import-nothing','Nothing new'],['import-one','Single collection file'],['import-result','Result + Undo'],['import-result-one','Result (one)']]]];
var cur=q.get('state')||'cols';
var bar=document.createElement('div');bar.className='viewer-bar';
bar.innerHTML='<a href="index.html">&larr; Index</a>'+PAGES.map(function(p){return '<a href="'+p[0]+'.html?state='+cur+'" class="'+(p[0]===NAME?'cur':'')+'">'+p[1]+'</a>'}).join('')+'<span>'+W+'x'+H+' dp</span>'
 +STATES.map(function(g){return '<span class="grp"><span>'+g[0]+':</span>'+g[1].map(function(s){return '<a href="#" data-st="'+s[0]+'" class="'+(s[0]===cur?'cur':'')+'">'+s[1]+'</a>'}).join('')+'</span>'}).join('');
body.insertBefore(bar,body.firstChild);
bar.addEventListener('click',function(e){var a=e.target.closest('[data-st]');if(!a)return;e.preventDefault();cur=a.dataset.st;
 bar.querySelectorAll('[data-st]').forEach(function(x){x.classList.toggle('cur',x.dataset.st===cur)});
 bar.querySelectorAll('a[href*=".html"]').forEach(function(x){x.href=x.href.split('?')[0]+'?state='+cur});apply(cur);render();});
var wrap=document.getElementById('dwrap'),dev=view.parentNode;
dev.style.width=(W+16)+'px';dev.style.height=(H+16)+'px';
function fit(){var s=Math.min((innerWidth-40)/(W+16),(innerHeight-bar.offsetHeight-40)/(H+16),1);dev.style.transform='scale('+s+')';wrap.style.width=(W+16)*s+'px';wrap.style.height=(H+16)*s+'px';var pm=document.getElementById('pm');if(pm)place(pm)}
addEventListener('resize',fit);
apply(cur);render();fit();render();
})();

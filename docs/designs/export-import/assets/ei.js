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
info:"M12 2C6.48 2 2 6.48 2 12s4.48 10 10 10 10-4.48 10-10S17.52 2 12 2zm1 15h-2v-6h2v6zm0-8h-2V7h2v2z",
folder:"M10 4H4c-1.1 0-1.99.9-1.99 2L2 18c0 1.1.9 2 2 2h16c1.1 0 2-.9 2-2V8c0-1.1-.9-2-2-2h-8l-2-2z",
thumbdown:"M15 3H6c-.83 0-1.54.5-1.84 1.22l-3.02 7.05c-.09.23-.14.47-.14.73v2c0 1.1.9 2 2 2h6.31l-.95 4.57-.03.32c0 .41.17.79.44 1.06L9.83 23l6.59-6.59c.36-.36.58-.86.58-1.41V5c0-1.1-.9-2-2-2zm4 0v12h4V3h-4z"};
function ic(n,s){return '<svg viewBox="0 0 24 24"'+(s?' style="width:'+s+'px;height:'+s+'px"':'')+'><path d="'+I[n]+'"/></svg>'}

/* ---- sample data (all counts are consistent across screens) ---- */
var MINE={liked:{tv:5,mv:3},later:{tv:3,mv:2}};
var FILE={
 liked:{name:'Liked',tv:6,mv:4,overlap:4,mine:8,items:[['Andor','TV','2022'],['Slow Horses','TV','2022'],['Shogun','TV','2024'],['Arrival','Movie','2016'],['Past Lives','Movie','2023'],['Dune','Movie','2021']]},
 later:{name:'Watch later',tv:4,mv:3,overlap:2,mine:5,items:[['Silo','TV','2023'],['Fallout','TV','2024'],['Anora','Movie','2024'],['Challengers','Movie','2024'],['Heat','Movie','1995']]}
};
function hue(s){var h=0;for(var i=0;i<s.length;i++)h=(h*31+s.charCodeAt(i))%360;return h}
function th(s,cls){var h=hue(s);return '<div class="'+cls+'" style="background:linear-gradient(160deg,hsl('+h+',55%,38%),hsl('+(h+50)%360+',50%,16%))"></div>'}
function plural(n,w){return n+' '+w+(n===1?'':'s')}

/* ---- device and state ---- */
var body=document.body,W=+body.dataset.w,H=+body.dataset.h,NAME=body.dataset.name;
var q=new URLSearchParams(location.search);
var rail=W>=600,wide=W>=700,expanded=W>=900,phoneLand=H<500;
var S={overlay:null,hub:'normal',menuPreview:false,file:'ok',nothing:false,partial:false,exported:false,exp:{liked:true,later:true},toast:'',undoable:false,imp:null};
function resetImp(){
 var nothing=S.nothing;
 S.imp={liked:{on:true,mode:'merge',sel:nothing?{}:all('liked'),open:true},later:{on:!S.partial,mode:'merge',sel:nothing?{}:all('later'),open:true}};
}
function all(k){var o={};FILE[k].items.forEach(function(_,i){o[i]=1});return o}
function data(k){var f=JSON.parse(JSON.stringify(FILE[k]));if(S.nothing){f.items=[];f.tv=f.overlap;f.mv=0;f.total=f.overlap}else f.total=f.items.length+f.overlap;
 if(k==='later'&&S.partial){f.total=0;f.items=[];f.overlap=0;f.tv=0;f.mv=0}
 return f}
function count(o){return Object.keys(o).length}

function apply(st){
 S.overlay=null;S.hub='normal';S.file='ok';S.nothing=false;S.partial=false;S.menuPreview=false;S.exported=false;S.exp={liked:true,later:true};S.toast='';S.undoable=false;
 var p=st.split(':');var a=p[0];
 if(a==='menu')S.overlay='menu';
 if(a==='menu-future'){S.overlay='menu';S.menuPreview=true}
 if(a==='hub-empty')S.hub='empty';
 if(a==='hub-partial')S.hub='partial';
 if(a==='export-error')S.hub='error';
 if(a==='exporting'){S.overlay='exporting'}
 if(a==='share'){S.overlay='share'}
 if(a==='hub-some'){S.exp.later=false}
 if(a==='exported'){S.exported=true;S.toast='File created. Pick an app to send it.'}
 if(a==='import'||a==='import-replace'||a==='import-all-off'||a==='import-nothing'||a==='import-partial'||a==='import-result'||a==='import-invalid'||a==='import-newer'||a==='import-empty'){
  S.overlay='import';
  if(a==='import-nothing')S.nothing=true;
  if(a==='import-partial')S.partial=true;
  if(a==='import-invalid')S.file='invalid';
  if(a==='import-newer')S.file='newer';
  if(a==='import-empty')S.file='empty';
  resetImp();
  if(a==='import-replace'){S.imp.liked.mode='replace';S.imp.liked.open=false}
  if(a==='import-all-off'){S.imp.liked.on=false;S.imp.later.on=false}
  if(a==='import-result'){S.imp.liked.mode='merge';S.imp.later.mode='replace';S.overlay='result'}
 }
 if(!S.imp)resetImp();
}

/* ---- navigation ---- */
function nav(){
 var items=[['home','Home'],['like','Liked'],['later','Watch later'],['more','More']];
 var selMore=true; // the Export and import page is opened from More, so More stays highlighted
 var out=items.map(function(it){
  var sel=it[0]==='more'&&selMore;
  return '<button class="ni'+(sel?' sel':'')+'" data-act="more" aria-label="'+it[1]+'"><span class="pill">'+ic(it[0])+'</span>'+it[1]+'</button>';
 });
 if(rail){out.splice(3,0,'<div class="sp"></div>');return '<nav class="rail-nav">'+out.join('')+'</nav>'}
 return '<nav class="bottom-nav">'+out.join('')+'</nav>';
}

/* ---- hub (Export and import page) ---- */
function isEmpty(k){return S.hub==='empty'||(S.hub==='partial'&&k==='later')}
function expTotal(){var n=0;['liked','later'].forEach(function(k){if(!isEmpty(k)&&S.exp[k]){var m=MINE[k];n+=m.tv+m.mv}});return n}
function rowSum(k){
 var m=MINE[k],n=m.tv+m.mv,nm=k==='liked'?'Liked':'Watch later',ik=k==='liked'?'like':'later';
 if(isEmpty(k))return '<div class="sumrow empty">'+ic(ik,20)+'<div><b>'+nm+'</b><small>Empty - nothing to export</small></div></div>';
 var on=!!S.exp[k];
 return '<button class="sumrow tick" data-act="etog" data-k="'+k+'" role="checkbox" aria-checked="'+on+'" style="width:100%;text-align:left">'+ic(ik,20)+'<div><b>'+nm+'</b><small>'+plural(n,'title')+'</small></div><span class="cb'+(on?' on':'')+'" style="margin-left:auto">'+ic('check')+'</span></button>';
}
function hub(){
 var none=S.hub==='empty',tot=expTotal();
 var imp='<div class="card"><div class="chead"><div class="ico b">'+ic('folder')+'</div><div><h2>Import</h2><div class="sub">Open a file someone sent you. You choose what to import before anything changes.</div></div></div>'
  +'<button class="btn sec" data-act="pick">'+ic('file',20)+'Choose file</button></div>';
 var exp='<div class="card"><div class="chead"><div class="ico">'+ic('share')+'</div><div><h2>Export</h2><div class="sub">'+(none?'Create a file with your lists.':'Everything is selected. Untick a list to leave it out.')+'</div></div></div>'
  +rowSum('liked')+rowSum('later');
 if(S.hub==='error')exp+='<div class="box">'+ic('warn')+'<div><b>Could not create the file.</b><br>Your lists are unchanged. Check that the phone has free storage, then try again.</div></div>';
 if(none)exp+='<div class="box info">'+ic('info')+'<div>Nothing to export yet. Like a title or add one to Watch later first.</div></div>';
 var off=none||tot===0;
 var label=none?'Export and share':(tot===0?'Select a list to export':(S.hub==='error'?'Try again':'Export '+plural(tot,'title')+' and share'));
 exp+='<button class="btn '+(off?'off':'primary')+'" data-act="export">'+(off?'':ic('share',20))+label+'</button>';
 if(S.exported)exp+='<div class="note">'+ic('check',18)+'<span>Last export: today 14:32 - '+plural(tot,'title')+'</span></div>';
 else if(!off)exp+='<div class="note">'+ic('info',18)+'<span>Opens the Android share sheet. Nothing is sent until you pick an app.</span></div>';
 exp+='</div>';
 return '<div class="topbar gut"><h1>Export and import</h1></div><div class="scroll gut"><div class="cards">'+imp+exp+'</div></div>';
}
function bgfake(){
 return '<div class="topbar gut"><h1>Home</h1></div><div class="bgfake">'+['Top','Your picks'].map(function(t){return '<div><b>'+t+'</b><div class="row" style="margin-top:8px;overflow:hidden">'+['Andor','Dune','Silo','Heat','Anora','Arrival'].map(function(s){return th(s,'p')}).join('')+'</div></div>'}).join('')+'</div>';
}

/* ---- More menu ---- */
function menu(){
 var items='<button class="menuitem" data-act="open-hub"><div class="ico">'+ic('swap')+'</div><div><b>Export and import lists</b></div><span class="chev">'+ic('chev')+'</span></button>';
 if(S.menuPreview)items+='<div class="menuitem ghost"><div class="ico">'+ic('thumbdown')+'</div><div><b>Disliked</b></div><span class="chev">'+ic('chev')+'</span></div>';
 if(rail)return '<div class="scrim" data-act="close"></div><div class="sheet pop" style="left:88px;bottom:12px"><div class="shead" style="padding:4px 20px;border-bottom:1px solid var(--outline)"><h2 style="font-size:16px">More</h2></div><div style="padding:8px" role="menu" aria-label="More">'+items+'</div></div>';
 return '<div class="scrim" data-act="close"></div><div class="sheet bottom"><div class="handle"></div><div class="shead" style="border-bottom:1px solid var(--outline)"><h2>More</h2></div><div style="padding:8px 8px 16px">'+items+'</div></div>';
}

/* ---- share sheet (system UI imitation) ---- */
function share(){
 var apps=[['Telegram','#2AABEE','T'],['WhatsApp','#25D366','W'],['Gmail','#EA4335','M'],['Drive','#1FA463','D'],['Messages','#5B7CFA','S'],['Bluetooth','#3b82f6','B'],['Save to device','#6b7280','↓'],['Copy','#6b7280','C']];
 var sh='<div class="scrim" data-act="close"></div><div class="sheet bottom share" style="'+(rail?'left:50%;right:auto;transform:translateX(-50%);width:min(480px,100%)':'')+'"><div class="handle" style="background:#444"></div>'
  +'<div style="padding:8px 20px 12px;display:flex;gap:12px;align-items:center"><div style="width:44px;height:44px;border-radius:10px;background:#2a2d36;display:flex;align-items:center;justify-content:center;color:#8ab4ff">'+ic('file')+'</div><div style="min-width:0"><b style="font-size:14px;word-break:break-all">tv-guide-lists-2026-11-06.json</b><div style="font-size:12px;color:#9aa0ac">TV Guide - '+plural(expTotal(),'title')+' - 2 KB</div></div></div>'
  +'<div class="apps">'+apps.map(function(a){return '<button class="app1" data-act="close-sent"><span class="logo" style="background:'+a[1]+'">'+a[2]+'</span>'+a[0]+'</button>'}).join('')+'</div>'
  +'<div class="syslabel">Android share sheet - system UI, shown for context only</div></div>';
 return sh;
}

/* ---- Import ---- */
function totals(){
 var add=0,rem=0,on=0;
 ['liked','later'].forEach(function(k){var c=S.imp[k],d=data(k);if(!c.on||d.total===0)return;on++;
  if(c.mode==='merge')add+=count(c.sel);else{add+=d.items.length;rem+=d.mine-d.overlap}});
 return {add:add,rem:rem,on:on};
}
function lcard(k){
 var c=S.imp[k],d=data(k),dis=d.total===0;
 var sub=dis?'Empty in this file':plural(d.total,'title')+' in file';
 var h='<div class="lcard'+(c.on&&!dis?' on':'')+(dis?' dis':'')+'"><button class="lhead" data-act="tog" data-k="'+k+'" '+(dis?'disabled':'')+' role="switch" aria-checked="'+(c.on&&!dis)+'"><div><b>'+d.name+'</b><small>'+sub+'</small></div><span class="sw'+(c.on&&!dis?' on':'')+'"></span></button>';
 if(c.on&&!dis){
  var rem=d.mine-d.overlap,add=d.items.length;
  h+='<div class="lbody"><div class="seg" role="radiogroup"><button class="'+(c.mode==='merge'?'sel':'')+'" data-act="mode" data-k="'+k+'" data-m="merge">'+(c.mode==='merge'?ic('check',18):'')+'Merge</button><button class="'+(c.mode==='replace'?'sel rep':'')+'" data-act="mode" data-k="'+k+'" data-m="replace">'+(c.mode==='replace'?ic('check',18):'')+'Replace</button></div>';
  if(c.mode==='replace'){
   h+='<div class="expl">Your '+d.name+' list becomes exactly the list in the file.</div><div class="deltas"><span class="chip minus">'+plural(rem,'title')+' removed</span><span class="chip same">'+plural(d.overlap,'title')+' kept</span><span class="chip plus">'+add+' added</span></div>';
   if(rem>0)h+='<div class="box amber">'+ic('warn')+'<div>'+plural(rem,'title')+' you have now but that are not in the file will be removed from '+d.name+'. You can undo this right after.</div></div>';
  }else if(add===0){
   h+='<div class="box info">'+ic('info')+'<div><b>Nothing new.</b> All '+d.overlap+' titles are already in your '+d.name+'. Nothing will be added.</div></div>';
  }else{
   var n=count(c.sel);
   h+='<div class="expl">Only titles you do not have yet are added. Nothing is removed.</div>'
    +'<div class="selbar"><span class="c">'+n+' of '+add+' selected</span><button class="iconbtn" style="width:40px;height:40px" data-act="fold" data-k="'+k+'" aria-label="'+(c.open?'Hide':'Show')+' titles"><span style="display:flex;transform:rotate('+(c.open?-90:90)+'deg)">'+ic('chev')+'</span></button></div><div class="selbtns"><button class="btn sec sm'+(n===add?' dim':'')+'" data-act="all" data-k="'+k+'">Select all</button><button class="btn sec sm'+(n===0?' dim':'')+'" data-act="none" data-k="'+k+'">Select none</button></div>';
   if(c.open)h+='<div class="titles">'+d.items.map(function(t,i){var on=!!c.sel[i];return '<button class="trow'+(on?'':' un')+'" data-act="t" data-k="'+k+'" data-i="'+i+'" role="checkbox" aria-checked="'+on+'">'+th(t[0],'th')+'<div style="min-width:0"><b>'+t[0]+'</b><small>'+t[1]+' - '+t[2]+'</small></div><span class="cb'+(on?' on':'')+'">'+ic('check')+'</span></button>'}).join('')+'</div>';
  }
  h+='</div>';
 }
 return h+'</div>';
}
function importBody(){
 if(S.file==='invalid')return err('bad','warn','This is not a TV Guide lists file','The file could not be read. Ask your friend to export again from TV Guide, then choose the new file.');
 if(S.file==='newer')return err('am','warn','This file is from a newer version','It was made by a newer version of TV Guide. Update the app, then open the file again. Your lists are unchanged.');
 if(S.file==='empty')return err('','info','This file has no titles','The lists in this file are empty, so there is nothing to import.');
 return '<div class="file">'+ic('file')+'<div><b>tv-guide-lists-2026-11-06.json</b><small>Exported 6 Nov 2026 - '+plural(data('liked').total+data('later').total,'title')+'</small></div></div>'
  +'<div class="expl">Switch off any list you do not want. For the others choose Merge or Replace.</div>'+lcard('liked')+lcard('later');
}
function err(cls,icon,t,p){return '<div class="bigstate"><div class="circle '+cls+'">'+ic(icon)+'</div><h3>'+t+'</h3><p>'+p+'</p></div>'}
function importFoot(){
 if(S.file!=='ok')return '<div class="sfoot"><div class="btnrow"><button class="btn sec" data-act="close">Close</button>'+(S.file==='empty'?'':'<button class="btn primary" data-act="pick">Choose another file</button>')+'</div></div>';
 var t=totals(),label,cls='primary',summary='';
 if(t.on===0){label='Choose at least one list';cls='off'}
 else if(t.add===0&&t.rem===0){label='Nothing to import';cls='off';summary=S.nothing?'Every title in this file is already in your lists.':'No titles selected.'}
 else{
  var parts=[];if(t.add)parts.push('add '+plural(t.add,'title'));if(t.rem)parts.push('remove '+plural(t.rem,'title'));
  summary='This will '+parts.join(' and ')+'.';
  label=t.rem?'Import and remove '+t.rem:'Import '+plural(t.add,'title');
  if(t.rem)cls='warn';
 }
 return '<div class="sfoot">'+(summary?'<div class="sub" style="text-align:center">'+summary+'</div>':'')+'<button class="btn '+cls+'" data-act="do">'+label+'</button></div>';
}
function importSheet(){
 var kind=phoneLand?'full':(rail?'dialog':'bottom');
 var style=kind==='bottom'?'height:92%':(kind==='dialog'?'height:'+(expanded?'86%':'88%'):'');
 return '<div class="scrim" data-act="close"></div><div class="sheet '+kind+'" style="'+style+'">'+(kind==='bottom'?'<div class="handle"></div>':'')+'<div class="shead"><h2>Import lists</h2><button class="iconbtn" data-act="close" aria-label="Close">'+ic('close')+'</button></div><div class="sbody">'+importBody()+'</div>'+importFoot()+'</div>';
}
function resultSheet(){
 var t=totals(),lk=S.imp.liked,lt=S.imp.later,d1=data('liked'),d2=data('later');
 var lines=[];
 function line(k,c,d){
  if(!c.on)return;
  var txt=c.mode==='merge'?plural(count(c.sel),'title')+' added':'Replaced: '+plural(d.mine-d.overlap,'title')+' removed, '+d.items.length+' added';
  lines.push('<div class="resline">'+ic(k==='liked'?'like':'later',22)+'<div><b>'+d.name+'</b><small>'+txt+'</small></div></div>');
 }
 line('liked',lk,d1);line('later',lt,d2);
 var kind=phoneLand?'full':(rail?'dialog':'bottom');
 var style=kind==='bottom'?'height:auto':'';
 return '<div class="scrim"></div><div class="sheet '+kind+'" style="'+style+'">'+(kind==='bottom'?'<div class="handle"></div>':'')+'<div class="sbody" style="padding-top:12px"><div class="bigstate" style="padding:8px"><div class="circle ok">'+ic('check')+'</div><h3>Import complete</h3><p>Your lists are updated. Liked shows will get new-episode alerts.</p></div>'+lines.join('')+'</div><div class="sfoot"><div class="btnrow"><button class="btn sec" data-act="undo">Undo import</button><button class="btn primary" data-act="done">Done</button></div></div></div>';
}

/* ---- render ---- */
var view=document.getElementById('view');
function render(){
 var main;
 if(S.overlay==='menu')main=bgfake();else main=hub();
 var ov='';
 if(S.overlay==='menu')ov=menu();
 else if(S.overlay==='share')ov=share();
 else if(S.overlay==='import')ov=importSheet();
 else if(S.overlay==='result')ov=resultSheet();
 else if(S.overlay==='exporting')ov='<div class="scrim"></div><div class="sheet dialog" style="width:min(300px,86%)"><div class="progress"></div><div class="bigstate"><h3>Creating file...</h3><p>Collecting your lists</p></div></div>';
 var exportingMain=S.overlay==='exporting';
 view.className='app'+(rail?' rail':'')+(wide?' wide':'')+(expanded?' expanded':'');
 view.innerHTML=(rail?nav():'')+'<div class="main">'+main+'</div>'+(rail?'':nav())+ov+'<div class="toast'+(S.toast?' show':'')+'">'+'<span>'+S.toast+'</span>'+(S.undoable?'<button data-act="undotoast">Undo</button>':'')+'</div>';
}
var tm;
function toast(msg,undo){S.toast=msg;S.undoable=!!undo;render();clearTimeout(tm);tm=setTimeout(function(){S.toast='';S.undoable=false;render()},3000)}
function mutate(k,f){f(S.imp[k]);render();var sb=view.querySelector('.sbody');}
document.addEventListener('click',function(e){
 var b=e.target.closest('[data-act]');if(!b)return;
 var a=b.dataset.act,k=b.dataset.k,keep;
 var sb=view.querySelector('.sbody'),top=sb?sb.scrollTop:0;
 if(a==='more'){S.overlay='menu'}
 else if(a==='close'){S.overlay=null}
 else if(a==='close-sent'){S.overlay=null;S.exported=true}
 else if(a==='open-hub'){S.overlay=null}
 else if(a==='export'){if(S.hub==='empty'||expTotal()===0)return;S.overlay='exporting';render();setTimeout(function(){S.overlay='share';render()},900);return}
 else if(a==='etog'){S.exp[k]=!S.exp[k]}
 else if(a==='pick'){S.overlay='import';S.file='ok';resetImp()}
 else if(a==='tog'){S.imp[k].on=!S.imp[k].on}
 else if(a==='mode'){S.imp[k].mode=b.dataset.m}
 else if(a==='all'){S.imp[k].sel=all(k)}
 else if(a==='none'){S.imp[k].sel={}}
 else if(a==='fold'){S.imp[k].open=!S.imp[k].open}
 else if(a==='t'){var i=b.dataset.i,s=S.imp[k].sel;if(s[i])delete s[i];else s[i]=1}
 else if(a==='do'){S.overlay='result'}
 else if(a==='undo'){S.overlay=null;toast('Import undone. Your lists are as before.')}
 else if(a==='done'){S.overlay=null;toast('Lists imported',true)}
 else if(a==='undotoast'){S.toast='';S.undoable=false;toast('Import undone. Your lists are as before.')}
 render();
 var nsb=view.querySelector('.sbody');if(nsb)nsb.scrollTop=top;
});

/* ---- viewer chrome ---- */
var PAGES=[['small-phone-portrait','Small phone - portrait'],['small-phone-landscape','Small phone - landscape'],['large-phone-portrait','Large phone - portrait'],['large-phone-landscape','Large phone - landscape'],['tablet-portrait','Tablet - portrait'],['tablet-landscape','Tablet - landscape']];
var STATES=[['More menu',[['menu','Menu'],['menu-future','Menu + Disliked (preview)']]],
 ['Export',[['hub','Page'],['hub-empty','Empty lists'],['hub-partial','One list empty'],['hub-some','Only Liked ticked'],['exporting','Creating'],['share','Success: share sheet'],['exported','After sharing'],['export-error','Error']]],
 ['Import',[['import','Merge (default)'],['import-replace','Replace'],['import-partial','List empty in file'],['import-nothing','Nothing new'],['import-all-off','All switched off'],['import-result','Result + Undo'],['import-invalid','Invalid file'],['import-newer','Newer version'],['import-empty','Empty file']]]];
var cur=q.get('state')||'hub';
var bar=document.createElement('div');bar.className='viewer-bar';
bar.innerHTML='<a href="index.html">&larr; Index</a>'+PAGES.map(function(p){return '<a href="'+p[0]+'.html?state='+cur+'" class="'+(p[0]===NAME?'cur':'')+'">'+p[1]+'</a>'}).join('')+'<span>'+W+'x'+H+' dp</span>'
 +STATES.map(function(g){return '<span class="grp"><span>'+g[0]+':</span>'+g[1].map(function(s){return '<a href="#" data-st="'+s[0]+'" class="'+(s[0]===cur?'cur':'')+'">'+s[1]+'</a>'}).join('')+'</span>'}).join('');
body.insertBefore(bar,body.firstChild);
bar.addEventListener('click',function(e){var a=e.target.closest('[data-st]');if(!a)return;e.preventDefault();cur=a.dataset.st;
 bar.querySelectorAll('[data-st]').forEach(function(x){x.classList.toggle('cur',x.dataset.st===cur)});
 bar.querySelectorAll('a[href*=".html"]').forEach(function(x){x.href=x.href.split('?')[0]+'?state='+cur});apply(cur);render();});
var stage=document.getElementById('stage'),wrap=document.getElementById('dwrap'),dev=view.parentNode;
dev.style.width=(W+16)+'px';dev.style.height=(H+16)+'px';
function fit(){var s=Math.min((innerWidth-40)/(W+16),(innerHeight-bar.offsetHeight-40)/(H+16),1);dev.style.transform='scale('+s+')';wrap.style.width=(W+16)*s+'px';wrap.style.height=(H+16)*s+'px'}
addEventListener('resize',fit);
apply(cur==='hub'?'hub':cur);render();fit();
})();

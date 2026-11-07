(function(){
var I={
home:"M10 20v-6h4v6h5v-8h3L12 3 2 12h3v8z",
like:"M1 21h4V9H1v12zm22-11c0-1.1-.9-2-2-2h-6.31l.95-4.57.03-.32c0-.41-.17-.79-.44-1.06L14.17 1 7.59 7.59C7.22 7.95 7 8.45 7 9v10c0 1.1.9 2 2 2h9c.83 0 1.54-.5 1.84-1.22l3.02-7.05c.09-.23.14-.47.14-.73v-2z",
later:"M17 3H7c-1.1 0-1.99.9-1.99 2L5 21l7-3 7 3V5c0-1.1-.9-2-2-2z",
more:"M6 10c-1.1 0-2 .9-2 2s.9 2 2 2 2-.9 2-2-.9-2-2-2zm12 0c-1.1 0-2 .9-2 2s.9 2 2 2 2-.9 2-2-.9-2-2-2zm-6 0c-1.1 0-2 .9-2 2s.9 2 2 2 2-.9 2-2-.9-2-2-2z",
swap:"M16 17.01V10h-2v7.01h-3L15 21l4-3.99h-3zM9 3L5 6.99h3V14h2V6.99h3L9 3z",
chev:"M10 6L8.59 7.41 13.17 12l-4.58 4.59L10 18l6-6z",
back:"M20 11H7.83l5.59-5.59L12 4l-8 8 8 8 1.41-1.41L7.83 13H20v-2z",
close:"M19 6.41L17.59 5 12 10.59 6.41 5 5 6.41 10.59 12 5 17.59 6.41 19 12 13.41 17.59 19 19 17.59 13.41 12z",
star:"M12 17.27L18.18 21l-1.64-7.03L22 9.24l-7.19-.61L12 2 9.19 8.63 2 9.24l5.46 4.73L5.82 21z"};
function ic(n,s){return '<svg viewBox="0 0 24 24"'+(s?' style="width:'+s+'px;height:'+s+'px"':'')+'><path d="'+I[n]+'"/></svg>'}
function hue(s){var h=0;for(var i=0;i<s.length;i++)h=(h*31+s.charCodeAt(i))%360;return h}
function th(s,cls){var h=hue(s);return '<div class="'+cls+'" style="background:linear-gradient(160deg,hsl('+h+',55%,38%),hsl('+(h+50)%360+',50%,16%))"></div>'}

var body=document.body,W=+body.dataset.w,H=+body.dataset.h,NAME=body.dataset.name;
var q=new URLSearchParams(location.search);
var rail=W>=600,wide=W>=700,expanded=W>=900,phoneLand=H<500;
var PW=expanded?168:(W>=600?148:128);
var HH=phoneLand?220:(W>=600?(expanded?340:360):(H>=800?340:290));
var STATES=[
['Detail star',[['detail-before','Before'],['detail-after','After (fixed)']]],
['More menu',[['more-with','With Disliked'],['more-without','Without (0 disliked)']]],
['Disliked page',[['disliked','TV Shows'],['disliked-movies','Movies'],['disliked-empty','Empty section'],['disliked-flow','Last dislike removed']]],
['Home, nothing liked',[['home-hint','Hint shown'],['home-dismissed','Hint dismissed'],['home-anim','Play first like'],['home-liked','Liked (end state)']]]];
var state=q.get('state')||'detail-after';

/* ---------- shared pieces ---------- */
function nav(sel){
 var it=[['home','Home'],['like','Liked'],['later','Watch later'],['more','More']];
 var h=it.map(function(x){return '<button class="ni'+(x[0]===sel?' sel':'')+'" aria-label="'+x[1]+'"><span class="pill">'+ic(x[0])+'</span>'+x[1]+'</button>'}).join('');
 return rail?'<div class="rail-nav">'+h+'</div>':'<div class="bottom-nav">'+h+'</div>';
}
function row(titles,caps){return '<div class="row" style="--pw:'+PW+'px">'+titles.map(function(t,i){return '<div>'+th(t,'p')+'<div class="cap">'+(caps?caps[i]:t)+'</div></div>'}).join('')+'</div>'}
function rowsec(title,sub,titles,caps,more){return '<div class="rowsec gut"><div class="rowhead"><b>'+title+'</b><i>'+sub+'</i><u>See all</u></div>'+row(titles,caps)+'</div>'}
function seg(a){return '<div class="seg"><button class="'+(a==='tv'?'sel':'')+'">TV Shows</button><button class="'+(a==='mv'?'sel':'')+'">Movies</button></div>'}

/* ---------- detail ---------- */
function detail(after,dis){
 var meta='<div class="meta '+(after?'after':'before')+'" id="meta"><span>2024</span><span class="star">'+(after?ic('star'):'<span class="glyph">★</span>')+'<b>8.7</b></span><span>2h 30m</span><span class="svc">Apple TV+</span></div>';
 var btns='<div class="btns"><button class="pb">'+ic('like')+'Like</button><button class="pb dis flip'+(dis?' on':'')+'">'+ic('like')+(dis?'Disliked':'Dislike')+'</button><button class="pb">'+ic('later')+'Watch later</button></div>';
 var info='<div><div class="kick">TV show · Ongoing</div><h1>Shogun</h1>'+meta+btns+'</div>';
 var hero='<div class="dhero" style="background:linear-gradient(180deg,hsl(20,40%,22%),#0B0D12);--dpw:'+(wide?170:(W<380?104:130))+'px"><div class="bk"><button class="ibtn" style="background:#0006">'+ic('back')+'</button></div><div class="dh">'+th('Shogun','pp')+info+'</div></div>';
 var rest='<div class="chips"><span>Drama</span><span>History</span><span>War</span></div><p class="ov">In 1600 Japan, a shipwrecked English pilot is drawn into a struggle for power between rival lords. Overview shows four lines with a More button.</p><div class="tiles"><div class="tile">Last aired<b>23 Apr 2024</b></div><div class="tile">Coming soon<b>Not announced</b></div></div>';
 var c=dis?'<div class="callout">Tapping "Disliked" removes the dislike. This was the last disliked title, so the app goes back automatically (Home), without a message.</div>':'';
 var inner=(wide||phoneLand)?'<div style="display:flex;flex:1;min-height:0"><div style="flex:0 0 42%;overflow:auto;border-right:1px solid var(--outline)">'+hero+'</div><div class="scroll" style="padding-top:16px">'+rest+'</div></div>':'<div class="scroll">'+hero+rest+'</div>';
 return '<div class="main">'+c+inner+'</div>';
}
function zoomPanel(){
 function m(a){return '<div class="meta '+(a?'after':'before')+' guide"><span>2024</span><span class="star">'+(a?ic('star'):'<span class="glyph">★</span>')+'<b>8.7</b></span><span>2h 30m</span><span class="svc">Apple TV+</span></div>'}
 return '<div class="notes"><b>Star alignment, zoomed (dashed line = shared vertical centre)</b><div class="zoomrow" style="margin-top:10px"><div class="zoom"><h4>Before: items on different centres</h4>'+m(false)+'</div><div class="zoom"><h4>After: all items share one centre line</h4>'+m(true)+'</div></div>'+
 '<ul><li><b>Cause:</b> the star is a text glyph in a top-aligned flow row; the glyph comes from a fallback font with a different baseline, and the service pill is taller than the plain text items, so the star and year sit above the pill centre, so no common centre line exists.</li>'+
 '<li><b>Fix:</b> vertically centre every item of the meta line (same line, same centre), and draw the star as the core Star vector icon (16dp, amber) next to the number (bold, onBackground), the look already in the approved title-detail design. The pill, year and runtime keep their text styles. Every item is a 24dp-high box with its content centred (text uses LineHeightStyle Alignment.Center, Trim.Both so font padding does not push digits off centre), so one centre line passes through star, number, year, runtime and pill.</li>'+
 '<li><b>Unchanged:</b> genre chips stay where they are (owner decision). Applies to every size; in landscape two-pane the line is identical.</li></ul></div>';
}

/* ---------- More menu ---------- */
function moreBg(){return '<div class="main"><div class="topbar gut"><h1>Home</h1></div><div class="gut" style="opacity:.5">'+rowsec('Top','',['Andor','Dune','Silo','Heat','Anora','Arrival'])+'</div></div>'}
function menu(withD){
 var items=(withD?'<button class="mi"><div class="ico">'+ic('like')+'</div><div><b>Disliked</b><small>6 titles</small></div><span class="ch">'+ic('chev')+'</span></button>':'')+
  '<button class="mi"><div class="ico">'+ic('swap')+'</div><div><b>Export and import lists</b></div><span class="ch">'+ic('chev')+'</span></button>';
 if(withD)items=items.replace('<div class="ico">'+ic('like'),'<div class="ico" style="transform:scaleY(-1)">'+ic('like'));
 return '<div class="scrim"></div>'+(rail?'<div class="sheet popm"><h2>More</h2><div style="padding:8px">'+items+'</div></div>':'<div class="sheet bottom"><div class="handle"></div><h2>More</h2><div style="padding:8px 8px 16px">'+items+'</div></div>');
}

/* ---------- Disliked page ---------- */
var DTV=[['Emily in Paris','TV','Netflix','Comedy, Romance','2020','No new or upcoming episodes known'],['The Idol','TV','HBO','Drama, Music','2023','No new or upcoming episodes known'],['Love Is Blind','TV','Netflix','Reality','2020','New episode: Season 8, Episode 4'],['Wednesday','TV','Netflix','Comedy, Fantasy','2022','Coming soon: Fri 14 Nov, Season 3, Episode 7']];
var DMV=[['Cats','Movie','','Family, Musical','2019',''],['Morbius','Movie','','Action, Fantasy','2022','']];
function dcards(list){return '<div class="grid">'+list.map(function(t){return '<div class="lc">'+th(t[0],'p')+'<div><b>'+t[0]+'</b><small>'+(t[2]?t[2]+' · ':'')+t[3]+' · '+t[4]+'</small>'+(t[5]?'<small class="ep">'+t[5]+'</small>':'')+'</div></div>'}).join('')+'</div>'}
function dpage(which){
 var empty=which==='empty';
 var tv=which==='tv',body;
 if(tv)body=dcards(DTV);
 else if(which==='mv')body=dcards(DMV);
 else body='<div class="empty"><div class="c" style="transform:scaleY(-1)">'+ic('like')+'</div><h2>No disliked movies</h2><div>Movies you dislike are listed here. Use Dislike on a movie\'s detail screen.</div></div>';
 var note=(empty?'':'');
 return '<div class="main"><div class="topbar gut"><button class="ibtn" aria-label="Back">'+ic('back')+'</button><h1>Disliked</h1>'+(W>=600?'<div style="width:300px">'+seg(tv?'tv':'mv')+'</div>':'')+'</div>'+(W<600?'<div class="gut" style="padding-bottom:12px">'+seg(tv?'tv':'mv')+'</div>':'')+'<div class="scroll gut">'+body+'</div></div>';
}

/* ---------- Home ---------- */
function heroHome(showHint){
 return '<div class="gut"><div class="hero" style="--hh:'+HH+'px;background:linear-gradient(160deg,hsl(20,45%,30%),hsl(250,40%,14%))"><div class="shade"></div>'+th('Shogun','pp')+'<div style="min-width:0"><div class="kick">New episode S1E10 · Apple TV+</div><h2>Shogun</h2><div class="m">2024 · Drama, History · ★ 8.7</div><div class="btns"><button class="pb" id="likeBtn">'+ic('like')+'<span>Like</span></button><button class="pb flip">'+ic('like')+'Dislike</button></div></div>'+(showHint?'<div class="tip" id="tip" role="status"><span>Like a title to get suggestions</span><button class="x" id="hintX" aria-label="Dismiss hint">'+ic('close',18)+'</button><i class="tail" id="tail"></i></div>':'')+'</div></div>';
}
function reveal(id,cls,hidden,inner){return '<div class="reveal '+cls+(hidden?' hide':'')+'" id="'+id+'"><div class="in">'+inner+'</div></div>'}
function home(mode){
 // mode: hint | dismissed | liked | anim (starts like hint)
 var liked=mode==='liked';
 var showHint=mode==='hint'||mode==='anim';
  var picks=rowsec('Your picks','1 title',['Shogun'],['Drama, History']);
 var because=rowsec('Because you liked Shogun','5 similar shows',['Andor','Slow Horses','Silo','Fallout','Foundation'],['Drama','Drama, Thriller','Drama, Sci-Fi','Drama, Sci-Fi','Drama, Sci-Fi']);
 var top=rowsec('Top','',['Andor','Dune','Silo','Heat','Anora','Arrival'])+rowsec('Trending on Apple TV+','',['Severance','Ted Lasso','Foundation','Slow Horses','Silo']);
 var content=heroHome(showHint)+
  reveal('r1','slow'+(mode==='anim'?'':' noanim'),!liked,picks)+
  reveal('r2','slow late'+(mode==='anim'?'':' noanim'),!liked,because)+top;
 return '<div class="main"><div class="topbar gut"><h1>TV Guide</h1><div class="ibtn">'+ic('more',20)+'</div></div><div class="gut" style="padding-bottom:12px">'+seg('tv')+'</div><div class="scroll" id="homeScroll">'+content+'</div></div>';
}
function homeNotes(){
 return '<div class="notes"><b>First-like sequence (home-anim: tap Like on the hero, or use the buttons)</b>'+
 '<div class="tl"><code>0 ms</code><span>Like pops (300 ms), snackbar "Liked - Undo" slides up. The hint bubble, if still shown, fades out (150 ms). It is an overlay with no layout space, so nothing shifts because of it, and it never returns.</span>'+
 '<code>0-300 ms</code><span>"Your picks" row: height 0 to full, fades in and rises 24dp to 0 (300 ms, easing .2,0,0,1). Rows below (Top, Trending) shift down smoothly as the height grows.</span>'+
 '<code>80-380 ms</code><span>First "Because you liked" row: same motion, started 80 ms later (so it follows the first). Rows below keep sliding.</span>'+
 '<code>380 ms</code><span>Done. Total about 0.4 s. Honours reduced motion (instant). Row content is already composed, only the container animates (lazy item placement).</span>'+
 '<code>App start</code><span>No animation: a liked title already present means the rows are simply there; with nothing liked, the hint sits where the rows will later appear.</span></div>'+
 '<ul><li><b>Hint = small callout bubble anchored to the hero Like button.</b> It overlays the hero (absolute, above the button, tail pointing at Like) and takes NO layout space: the page is identical with and without it (compare the Hint shown and Hint dismissed states). Dismissed with X, or after a like: it fades out over 150 ms and leaves no trace and no shift.</li>'+
 '<li><b>Why not an inline row:</b> a row reserves space, looks like an empty container and leaves a gap. The bubble points at the control it explains and can simply vanish.</li>'+
 '<li><b>Look:</b> info-note colours (14283a / 264a66 / cfe8ff), 12dp corners, 13sp text, X with 48dp touch target, width up to 250dp clamped inside the hero (tail follows the button). It may cover some lower hero text but never the Like button. Shown at app start without entrance animation. One-time: never again after dismiss or the first like.</li>'+
 '<li>Because rows need candidates: if the first like has none, only "Your picks" appears.</li></ul></div>';
}

/* ---------- build ---------- */
function build(){
 var s=state,sel='home',main='',over='',snack='';
 if(s.indexOf('detail')===0){main=detail(s==='detail-after',false);sel=null}
 else if(s==='disliked-flow'){main=detail(true,true);sel=null}
 else if(s.indexOf('more')===0){main=moreBg();over=menu(s==='more-with')}
 else if(s==='disliked'){main=dpage('tv');sel='more'}
 else if(s==='disliked-movies'){main=dpage('mv');sel='more'}
 else if(s==='disliked-empty'){main=dpage('empty');sel='more'}
 else if(s.indexOf('home')===0){main=home(s.replace('home-',''));sel='home'}
 var html=main+over;
 var view=document.getElementById('view');
 view.className='app'+(rail?' rail':'')+(expanded?' expanded':'');
 var navHtml=sel===null?'':nav(sel==='more'||s.indexOf('more')===0?'more':sel);
 view.innerHTML=(rail?navHtml+html:html+navHtml);
 if(s.indexOf('more')===0){/* More highlighted */}
 hook();
}
function hook(){placeTip();
 var lb=document.getElementById('likeBtn'),hx=document.getElementById('hintX');
 if(hx)hx.onclick=function(){collapseHint()};
 if(lb)lb.onclick=function(){firstLike()};
}
function collapseHint(){var t=document.getElementById('tip');if(!t)return;t.classList.add('gone');setTimeout(function(){t.remove()},160)}
function placeTip(){
 var t=document.getElementById('tip'),b=document.getElementById('likeBtn');if(!t||!b)return;
 var col=b.offsetParent,hero=col.parentNode;
 var hw=hero.clientWidth,w=Math.min(250,hw-24),cx=col.offsetLeft+b.offsetLeft+b.offsetWidth/2;
 var left=Math.max(12,Math.min(cx-w/2,hw-12-w));
 t.style.width=w+'px';t.style.left=left+'px';t.style.bottom=(hero.clientHeight-(col.offsetTop+b.offsetTop)+10)+'px';
 document.getElementById('tail').style.left=(cx-left-6)+'px';
}
function firstLike(){
 var lb=document.getElementById('likeBtn');if(!lb||lb.classList.contains('on'))return;
 lb.classList.add('on','pop');lb.querySelector('span').textContent='Liked';
 collapseHint();
 ['r1','r2'].forEach(function(id){var e=document.getElementById(id);if(e)e.classList.remove('hide')});
 var sn=document.createElement('div');sn.className='snack';sn.innerHTML='Liked<b>Undo</b>';
 document.querySelector('.main').appendChild(sn);setTimeout(function(){sn.remove()},3000);
}
function resetHome(){build()}

/* ---------- page chrome ---------- */
function chrome(){
 var bar=document.createElement('div');bar.className='bar';
 bar.innerHTML='<span><a href="index.html">Index</a></span>'+STATES.map(function(g){return '<div class="g"><span>'+g[0]+':</span>'+g[1].map(function(x){return '<a class="'+(x[0]===state?'cur':'')+'" href="?state='+x[0]+'">'+x[1]+'</a>'}).join('')+'</div>'}).join('');
 document.body.insertBefore(bar,document.body.firstChild);
 var st=document.getElementById('stage');
 if(state==='detail-before'||state==='detail-after')st.insertAdjacentHTML('beforeend',zoomPanel());
 if(state==='home-anim'){
  st.insertAdjacentHTML('afterbegin','<div class="ctl"><button id="play">Play first like</button><button class="s" id="reset">Reset</button></div>');
  document.getElementById('play').onclick=firstLike;document.getElementById('reset').onclick=resetHome;
 }
 if(state.indexOf('home')===0)st.insertAdjacentHTML('beforeend',homeNotes());
 if(state==='disliked-flow'||state.indexOf('disliked')===0)st.insertAdjacentHTML('beforeend','<div class="notes"><b>Disliked page rules</b><ul><li>Reached from More; More stays highlighted. Back arrow returns to the previous screen. Entry hidden when 0 disliked titles.</li><li>Layout as the Liked page: title, TV Shows | Movies toggle, cards in MyListSorter order, no thumb or bookmark on cards, no subtitle. Tap opens the detail screen; tapping "Disliked" there removes the dislike.</li><li>Always lists every disliked title (ignores the "Show disliked" filter). Each section has its own empty state; it is not hidden while the other section has titles.</li><li>Removing the last dislike while on the page (from the detail opened from it) navigates back automatically to the screen before the page, since the page and its More entry would no longer exist. The section toggle is not auto-switched.</li></ul></div>');
 if(state.indexOf('more')===0)st.insertAdjacentHTML('beforeend','<div class="notes"><b>More menu</b><ul><li>Disliked is the first entry (thumb-down tile, count as subtitle), then Export and import lists. Hidden entirely at 0 disliked titles; the menu then looks as before.</li><li>Bottom sheet with the bottom bar, 300dp popup beside the rail.</li></ul></div>');
}
function fit(){
 var wrap=document.getElementById('dwrap'),dev=wrap.firstElementChild;
 var bw=document.body.clientWidth-40,bh=window.innerHeight-90;
 var sc=Math.min(1,bw/W,bh/H);if(sc<.3)sc=.3;
 dev.style.width=W+'px';dev.style.height=H+'px';dev.style.transform='scale('+sc+')';
 wrap.style.width=W*sc+'px';wrap.style.height=H*sc+'px';
}
document.getElementById('stage').innerHTML='<div class="dwrap" id="dwrap"><div class="device"><div class="app" id="view"></div></div></div>';
build();chrome();fit();window.addEventListener('resize',fit);
})();

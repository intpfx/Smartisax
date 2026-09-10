/* Packaged presentation client. Playback belongs exclusively to native MediaSessionService. */
(() => {
  const $ = id => document.getElementById(id);
  const reduced = matchMedia('(prefers-reduced-motion: reduce)');
  let state = { visible:true, playing:false, progress:0, currentTime:0, duration:0, trackID:'',
    title:'', artist:'', album:'', artwork:'', surface:'fluid', lines:[], results:[], query:'' };
  let artwork = '', requestedArtwork = '', artworkEpoch = 0, searchOpen = false, scrubbing = false;
  let previewTime = null, gesture = null, gpuStatus = '', releaseTimer = 0, cacheTimer = 0;
  const resultThemes=new Map(), pendingThemes=new Set();
  let geometry = GiftRenderer.geometry(innerWidth,innerHeight), renderer = null;
  const send = (action, body={}) => window.SmartisaxNative?.postMessage(JSON.stringify({action,trackID:state.trackID,...body}));
  const frame = $('moon');
  function applyGeometry(g) {
    geometry = g;
    frame.style.setProperty('--music-moon-left', `${g.x-g.r}px`);
    frame.style.setProperty('--music-moon-top', `${g.y-g.r}px`);
    frame.style.setProperty('--music-moon-size', `${g.r*2}px`);
  }
  function status() { $('status').textContent = state.message || (gpuStatus === 'unavailable' && effectiveSurface() !== 'artwork' ? '当前系统无法呈现流体月面' : ''); }
  const hasCurrentArtwork = () => !!artwork && artwork === state.artwork && state.artworkTrackID === state.trackID;
  function effectiveSurface() { return state.surface === 'artwork' && hasCurrentArtwork() ? 'artwork' : 'fluid'; }
  function setSurface() {
    clearTimeout(releaseTimer);
    const surface = effectiveSurface();
    if (surface === 'artwork') {
      frame.dataset.surface = 'artwork';
      document.body.dataset.renderSurface = 'artwork';
      releaseTimer = setTimeout(()=>renderer.setState({enabled:false}),reduced.matches?0:560);
    } else {
      renderer.setState({enabled:true});
      if (renderer.snapshot().status === 'webgpu') {
        frame.dataset.surface = 'fluid';
        document.body.dataset.renderSurface = 'fluid';
      }
    }
    frame.dataset.artworkMotion = surface === 'artwork' ? state.playing && state.visible ? 'spinning':'paused' : 'hidden';
    status();
  }
  renderer = GiftRenderer.create($('fluid'), {
    onGeometry:applyGeometry,
    onStatus(next, detail) { gpuStatus=next; status(); console.info('Gift renderer',next,detail?.code||''); },
    onFirstFrame() {
      if(effectiveSurface()==='fluid') {
        frame.dataset.surface='fluid'; document.body.dataset.renderSurface='fluid';
      }
    },
  });
  function replaceArtwork(container,source,isDisc) {
    container.querySelectorAll('.is-outgoing').forEach(e=>e.remove());
    container.querySelectorAll('.is-current').forEach(e=>{
      e.className='music-artwork-transition-layer is-outgoing';
      setTimeout(()=>e.remove(),560);
    });
    if(source) {
      const layer=document.createElement('span'); layer.className='music-artwork-transition-layer is-current is-entering';
      layer.dataset.artworkLayer='current';
      const image=new Image(); image.alt=''; image.draggable=false; image.decoding='async';
      image.className='music-artwork-transition-image'+(isDisc?' music-moon-artwork-disc':'');
      image.src=source; layer.append(image); container.append(layer);
      setTimeout(()=>layer.classList.remove('is-entering'),560);
    }
    container.dataset.artworkPresence=source?'present':'empty';
    container.dataset.artworkPhase='transitioning';
    setTimeout(()=>container.dataset.artworkPhase='stable',560);
  }
  function requestArtwork(source) {
    requestedArtwork=source;
    const epoch=++artworkEpoch;
    async function commit() {
      if(epoch!==artworkEpoch) return;
      artwork=source;
      replaceArtwork($('backdrop'),source,false); replaceArtwork($('disc'),source,true);
      setSurface();
      const palette=await GiftTheme.extract(source||null);
      if(epoch!==artworkEpoch) return;
      $('experience').style.setProperty('--music-theme-rgb',palette.accentRgb);
      $('experience').style.setProperty('--music-theme-accent',palette.accent);
    }
    if(!source) { void commit(); return; }
    const image=new Image(); image.onload=()=>void commit();
    image.onerror=()=>{
      if(epoch!==artworkEpoch) return;
      // Retain requestedArtwork: a repeated native progress report must not retry a failed URL.
      artwork=''; replaceArtwork($('backdrop'),'',false);replaceArtwork($('disc'),'',true);setSurface();
    }; image.src=source;
  }
  const search=SmartisaxSearchOrbit.init({root:$('search'),input:$('query'),results:$('results'),dot:$('dot'),
    onQuery:query=>send('query',{query}),onSearch:query=>send('search',{query}),
    onSelect:track=>{send('select',{id:track.id});setSearch(false);},onClose:()=>setSearch(false)});
  function renderSearch() {
    const results=(state.results||[]).map(track=>({...track,accent:resultThemes.get(track.artwork)}));
    search.render({query:state.query,results,searching:state.searching});
    for(const track of results) {
      if(!track.cached||!track.artwork||resultThemes.has(track.artwork)||pendingThemes.has(track.artwork))continue;
      const source=track.artwork;pendingThemes.add(source);
      GiftTheme.extract(source).then(palette=>{
        resultThemes.set(source,palette.accentRgb.trim().split(/\s+/).map(Number));
        if(state.results.some(item=>item.artwork===source))renderSearch();
      }).catch(()=>resultThemes.set(source,[])).finally(()=>pendingThemes.delete(source));
    }
  }
  function setSearch(open) {
    if(open===searchOpen) return;
    searchOpen=open; gesture?.cancel(); scrubbing=false;previewTime=null;
    $('experience').dataset.searchOpen=String(open); $('actions').dataset.searchOpen=String(open);
    $('dot').setAttribute('aria-label',open?'返回播放画面':state.trackID?'搜索其他歌曲':'搜索歌曲');
    search.setOpen(open);send('search-visibility',{open});
  }
  window.smartisaxCloseSearch=()=>setSearch(false);
  $('dot').addEventListener('click',()=>setSearch(!searchOpen));
  $('title').addEventListener('click',()=>send('cache'));
  gesture=SmartisaxMoonGesture.init({element:$('moon-control'),
    getState:()=>({currentTime:state.currentTime,duration:state.duration,trackAvailable:!!state.trackID,
      hasArtwork:hasCurrentArtwork(),surface:effectiveSurface()}),getGeometry:()=>geometry,
    onToggle:()=>send('toggle'),
    onSurfaceToggle:()=>{state.surface=effectiveSurface()==='fluid'?'artwork':'fluid';setSurface();send('surface',{surface:state.surface});},
    onSeek:seconds=>{previewTime=seconds;send('seek',{seconds});renderProgress();},
    onFluidTap:({clientX,clientY})=>renderer.pulse(clientX,clientY),
    onScrubbingChange:value=>{scrubbing=value;frame.dataset.scrubbing=String(value);if(!value)previewTime=null;
      renderer.setState({scrubbing:value,progress:state.duration?((previewTime??state.currentTime)/state.duration):0});},
    onHoldState:value=>frame.dataset.holdState=value,
  });
  function renderProgress() {
    const progress=state.duration>0?Math.min(1,Math.max(0,(previewTime??state.currentTime)/state.duration)):0;
    frame.style.setProperty('--music-progress',progress);
    $('progress').style.strokeDasharray=`${progress*2*Math.PI*48.8} ${2*Math.PI*48.8}`;
    if(scrubbing)renderer.setState({scrubbing,progress});
  }
  window.smartisaxRender=next=>{
    const previous=state;
    state={...state,...next};
    if(state.trackID!==previous.trackID||!state.visible) { gesture.cancel();scrubbing=false;previewTime=null; }
    document.body.dataset.visible=String(state.visible);
    frame.dataset.playing=String(state.playing);
    frame.dataset.artworkMotion=effectiveSurface()==='artwork'?state.playing&&state.visible?'spinning':'paused':'hidden';
    $('moon-control').setAttribute('aria-pressed',String(state.playing));
    $('moon-control').setAttribute('aria-label',`${state.playing?'暂停':'播放'}；转动月面调节进度；${hasCurrentArtwork()?'长按切换月面与专辑封面':'暂无专辑封面'}`);
    $('title').hidden=!state.trackID;
    $('title-ink').textContent=state.title; $('title-ink').dataset.title=state.title;
    $('artist').textContent=[state.artist,state.album].filter(Boolean).join(' · ');
    const cache=state.cacheState||'available';
    if(cache!==previous.cacheState) {
      clearTimeout(cacheTimer);
      // Keep the real remove transition visible after the atomic native commit.
      if(previous.cacheState==='removing'&&cache==='available') cacheTimer=setTimeout(()=>$('title').dataset.cacheState=cache,720);
      else $('title').dataset.cacheState=cache;
    }
    $('title').style.setProperty('--cache-progress',state.cacheProgress||0);
    $('title').setAttribute('aria-label',`${cache==='saved'?'从本地清理':cache==='saving'?'取消缓存':'缓存到本地'} ${state.title}`);
    $('actions').dataset.searching=String(state.searching||state.loading||false);
    $('actions').dataset.dotMotion=SmartisaxSearchOrbit.resolveMusicSearchDotMotion(!!state.searching,searchOpen,!!state.trackID);
    GiftLyrics.render($('lyrics'),{lines:state.lines,currentTime:previewTime??state.currentTime});
    if(state.artwork!==requestedArtwork)requestArtwork(state.artwork||'');
    if(state.surface!==previous.surface || state.trackID!==previous.trackID || state.artworkTrackID!==previous.artworkTrackID)setSurface();
    renderSearch();
    renderer.setState({playing:state.playing,visible:state.visible,scrubbing,progress:state.progress});
    renderProgress();status();
  };
  document.fonts.ready.then(()=>{ $('stage').dataset.fontReady='true';$('anchor').dataset.fontReady='true'; });
  Promise.all([document.fonts.load('32px "Momo Album Handwriting"'),document.fonts.load('48px "Xiaodou Utopia Handwriting"')]).catch(()=>{});
  document.addEventListener('visibilitychange',()=>{if(document.hidden){gesture.cancel();scrubbing=false;previewTime=null;}});
  document.addEventListener('contextmenu',event=>{if(!(event.target instanceof HTMLInputElement))event.preventDefault();});
  window.addEventListener('pagehide',()=>{gesture.cancel();renderer.setState({visible:false});});
  window.addEventListener('pageshow',()=>renderer.setState({visible:state.visible}));
  // Read-only diagnostics used by the local acceptance harness, never an audio mock.
  window.smartisaxDiagnostics=()=>({trackID:state.trackID,currentTime:state.currentTime,duration:state.duration,
    playing:state.playing,surface:effectiveSurface(),searchOpen,cacheState:state.cacheState,renderer:renderer.snapshot()});
  send('ready');
})();

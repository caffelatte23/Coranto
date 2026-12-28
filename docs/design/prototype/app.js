// Coranto プロトタイプ（案A 流し見カード、2026-12-28）。画面と動きをこのファイルにまとめた。
{
  const $ = (s, r = document) => r.querySelector(s), $$ = (s, r = document) => [...r.querySelectorAll(s)];
  const app = $('#app'), TH = window.THUMBS;
  const esc = s => String(s).replace(/[&<>"']/g, c => `&#${c.charCodeAt(0)};`);

  // ---- 記事とソース（試作用の見本） ----
  const SRC = {
    kb: { n: 'Kotlin Blog', c: '#7A6BB8', d: 'blog.jetbrains.com' }, zn: { n: 'Zenn', c: '#4F8FC9', d: 'zenn.dev' }, qi: { n: 'Qiita', c: '#6E9E4A', d: 'qiita.com' },
    cf: { n: 'Cloudflare Blog', c: '#C77B45', d: 'blog.cloudflare.com' }, ad: { n: 'Android Developers', c: '#4E9C70', d: 'android-developers.googleblog.com' },
    wd: { n: 'web.dev', c: '#4A6FA8', d: 'web.dev' }, an: { n: 'Anthropic', c: '#B0684A', d: 'www.anthropic.com' }, pk: { n: 'Publickey', c: '#8A7A55', d: 'www.publickey1.jp', err: true },
  };
  const A = [
    ['kotlin', 'Android', 'kb', '18分前', 'code', 4, 'Kotlin 2.3 が公開、Compose のビルドが速くなった', '変更のない画面をまるごと読み飛ばすようになった。手元の計測と、設定で気をつける点。'],
    ['room', 'Android', 'zn', '32分前', 'ogp', 12, 'Room から SQLDelight に移して分かった、良い点と困った点', '移行の手順と、型の扱いで迷ったところ。'],
    ['wm', 'Android', 'qi', '1時間前', 'ui', 5, 'WorkManager が止まる原因を、ログから追いかけた', '定期実行が止まった朝から、省電力と書き方の両方を見直した。'],
    ['cfrss', 'インフラ', 'cf', '2時間前', 'diagram', 3, 'Cloudflare Workers で RSS を配信する、いちばん小さい構成', 'ファイル1つで自分用のフィードを配るところまで。'],
    ['gha', 'インフラ', 'zn', '3時間前', 'chart', 5, 'GitHub Actions の待ち時間を半分にした手順', '待っている場所を数えてから、並べ直した。'],
    ['back', 'Android', 'ad', '5時間前', 'phone', 3, 'Android 16 の「予測型の戻る操作」に対応するときのメモ', '戻る途中の見せ方をアプリ側で決める。'],
    ['claude', 'AI', 'an', '6時間前', null, 4, 'エージェントにツールを渡すときの設計の考え方', '道具の数を絞り、説明を短く保つ。'],
    ['hono', 'Web', 'qi', '昨日', 'code2', 4, 'Hono で作る、いちばん小さな投稿API', '受け取る、確かめる、返すの3つだけ。'],
    ['perf', 'Web', 'wd', '昨日', 'chart', 4, '表示速度の測り方を見直す', '待たされたと感じる場面ごとに測る。'],
    ['webview', 'Android', 'zn', '昨日', 'phone', 8, 'WebView の表示が崩れる端末を、手元で再現するまで', '文字サイズと表示倍率をそろえて追い込んだ。'],
    ['wal', 'インフラ', 'qi', '昨日', 'diagram', 5, 'SQLite の WAL を図で理解する', '控えを取るから、読み書きがぶつからない。'],
    ['readme', 'AI', 'zn', '昨日', null, 4, 'エージェントに読ませる README の書き方', '人向けとエージェント向けを分けて書く。'],
    ['logs', 'AI', 'zn', '2日前', 'code', 3, 'AIに渡すログを、短くしてから渡す', '前後の数行と変更点だけのほうが答えが安定した。'],
    ['rss', 'Web', 'zn', '3日前', 'ogp', 3, 'RSS と Atom の違いを、実物を並べて確かめる', '日付と本文の入れ方が違う。'],
    ['gradle', 'Android', 'zn', '3日前', 'chart', 5, 'Gradle のキャッシュを CI で効かせる', '残すものは少ないほど速い。'],
    ['play', 'Android', 'qi', '4日前', 'phone', 15, '個人開発のアプリを Google Play で公開するまでの手順', '作り終えてからの準備と順番。'],
    ['edge', 'インフラ', 'cf', '5日前', 'diagram', 6, 'エッジで動く小さなキューの作り方', '順番待ちを分けて、失敗した分だけやり直す。'],
    ['a11y', 'Web', 'wd', '6日前', 'ui', 5, '読み上げで使えるカード一覧の作り方', '1枚に1つの押す場所と、まとめた読み上げ。'],
  ].map(([id, cat, s, tm, k, m, t, sum], i) => ({ id, cat, s, tm, k, m, t, sum, i }));
  const by = Object.fromEntries(A.map(a => [a.id, a]));
  const FRESH = [
    ['shared', 'Android', 'ad', 'いま', 'phone', 4, '画面の切り替えを、1枚の絵でつなぐ', '一覧の絵がそのまま次の画面の絵になる。'],
    ['agentci', 'AI', 'zn', 'いま', 'code2', 3, 'CIの失敗をエージェントに直させるときの線引き', 'まかせる範囲と、人が見る場所。'],
  ].map(([id, cat, s, tm, k, m, t, sum]) => ({ id, cat, s, tm, k, m, t, sum, i: -1 }));
  FRESH.forEach(a => by[a.id] = a);

  // ---- 状態 ----
  const KEY = 'coranto-proto-2';
  const fresh = () => ({ order: A.map(a => a.id), read: ['perf', 'rss'], saved: ['room', 'wal', 'play', 'gradle'], done: ['rss'], set: { mode: 'system', fs: 1, every: 60, wifi: false, ai: true, web: true }, hint: 0, srcs: Object.keys(SRC), added: [], pulled: false });
  let S = fresh();
  try { const o = JSON.parse(localStorage.getItem(KEY)); if (o) S = { ...S, ...o, set: { ...S.set, ...o.set } }; } catch (e) {}
  const keep = () => { try { localStorage.setItem(KEY, JSON.stringify(S)); } catch (e) {} };
  let cat = 'すべて', only = null, savedTab = 'todo', quick = false;

  // ---- テーマ ----
  const darkQ = matchMedia('(prefers-color-scheme: dark)');
  function paint() {
    const d = S.set.mode === 'dark' || (S.set.mode === 'system' && darkQ.matches);
    document.documentElement.dataset.mode = d ? 'dark' : 'light';
    document.documentElement.style.setProperty('--fs', S.set.fs);
  }
  darkQ.addEventListener('change', paint);

  // ---- 部品 ----
  const IC = {
    search: 'M20 20l-4-4M18 11a7 7 0 1 1-14 0 7 7 0 0 1 14 0z', settings: 'M4 8h9.5M18.5 8H20M4 16h1.5M10.5 16H20M18.5 8a2.5 2.5 0 1 1-5 0 2.5 2.5 0 0 1 5 0zM10.5 16a2.5 2.5 0 1 1-5 0 2.5 2.5 0 0 1 5 0z',
    back: 'M15 5l-7 7 7 7', close: 'M6 6l12 12M18 6L6 18', save: 'M7 4h10v16l-5-4-5 4z', share: 'M12 4v11M7 9l5-5 5 5M5 14v5h14v-5', plus: 'M12 5v14M5 12h14',
    spark: 'M12 3v4M12 17v4M3 12h4M17 12h4M6 6l2.5 2.5M15.5 15.5L18 18M6 18l2.5-2.5M15.5 8.5L18 6', open: 'M14 4h6v6M20 4l-9 9M18 14v6H4V6h6', filter: 'M4 6h16M7 12h10M10 18h4', check: 'M5 12l5 5 9-10', dots: 'M12 6h.01M12 12h.01M12 18h.01', lock: 'M7 11V8a5 5 0 0 1 10 0v3M6 11h12v9H6z',
  };
  const ic = (n, s = 22, w = 2) => `<svg class="ic" width="${s}" height="${s}" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="${w}" stroke-linecap="round" stroke-linejoin="round" aria-hidden="true"><path d="${IC[n]}"/></svg>`;
  const ib = (n, label, act, id = '') => `<button class="ib" aria-label="${label}" data-act="${act}"${id ? ` data-id="${id}"` : ''}>${ic(n)}</button>`;
  const pic = k => `<div class="pic"><svg viewBox="0 0 160 90" preserveAspectRatio="xMidYMid slice" aria-hidden="true">${TH[k]}</svg></div>`;
  const fav = (s, big) => `<span class="fav" aria-hidden="true" style="background:${SRC[s].c}">${SRC[s].n[0]}</span>`;
  const meta = (a, extra = '') => `<span class="meta">${fav(a.s)}<span>${esc(SRC[a.s].n)}・${a.tm}${S.saved.includes(a.id) ? '・<span class="saved-mark">保存済み</span>' : ''}${extra}</span></span>`;
  const cls = a => S.read.includes(a.id) ? ' is-read' : '';
  const label = a => `${a.t}。${SRC[a.s].n}、${a.tm}${S.read.includes(a.id) ? '、既読' : ''}${S.saved.includes(a.id) ? '、保存済み' : ''}`;
  const face = (a, inner) => `<article class="row${cls(a)}" data-id="${a.id}" tabindex="0" role="link" aria-label="${esc(label(a))}"><div class="under l">保存</div><div class="under r">既読</div><div class="face">${inner}</div></article>`;
  const card = a => face(a, `<div class="big">${pic(a.k)}<div class="txt">${meta(a)}<h2>${esc(a.t)}</h2></div></div>`);
  const line = (a, extra = '') => face(a, `<div class="line"><div class="txt">${meta(a)}<h3>${esc(a.t)}</h3>${extra}</div>${a.k ? pic(a.k) : ''}</div>`);

  // 詳細設計書 3章の feedLayout と同じ並べ方: 最初は大2＋小3、その後は大1＋小3。画像のない記事は大きくしない
  function feedLayout(items) {
    const out = []; let slot = 0, first = true;
    for (const it of items) {
      const bigCount = first ? 2 : 1;
      out.push(slot < bigCount && it.k ? ['card', it] : ['line', it]);
      slot++;
      if (slot === bigCount + 3) { slot = 0; first = false; out.push(['gap']); }
    }
    return out;
  }

  // ---- ホーム ----
  const CATS = ['すべて', 'Android', 'Web', 'AI', 'インフラ'];
  function homeItems() {
    return S.order.map(i => by[i]).filter(a => S.srcs.includes(a.s) && (only ? a.s === only : cat === 'すべて' || a.cat === cat));
  }
  function drawHome(keepScroll = true) {
    const v = $('#home'), y = v.scrollTop;
    const items = homeItems();
    const rows = feedLayout(items).map(([k, a]) => k === 'gap' ? '<div class="gap"></div>' : k === 'card' ? card(a) : line(a)).join('');
    v.innerHTML = `<header class="top"><h1>Coranto</h1>${ib('settings', '設定', 'push', 'settings')}</header>
      <button class="searchbar" data-act="push" data-id="search">${ic('search', 20)}<span>記事やフィードをAIで探す</span></button>
      <div class="ptr"><div><i class="spin"></i>新しい記事を取りに行っています</div></div>
      ${only ? `<div class="filter"><span>${esc(SRC[only].n)} の記事だけ</span>${ib('close', '絞り込みをやめる', 'unonly')}</div>` : `<nav class="chips" aria-label="分野">${CATS.map(c => `<button class="chip" data-act="cat" data-id="${c}" aria-pressed="${c === cat}">${c}</button>`).join('')}</nav>`}
      <div class="feed">${rows || '<div class="empty">この分野の記事はまだありません。</div>'}${items.length ? '<div class="empty" style="padding:24px">ここまでです。上で下に引くと、新しい記事を取りに行きます。</div>' : ''}</div>`;
    if (keepScroll) v.scrollTop = y;
    bindRows(v);
  }

  // ---- あとで読む ----
  function drawSaved() {
    const v = $('#saved');
    let ids = savedTab === 'todo' ? S.saved.filter(i => !S.done.includes(i)) : S.done.filter(i => S.saved.includes(i));
    if (quick) ids = ids.filter(i => by[i].m <= 5);
    v.innerHTML = `<header class="top"><h1>あとで読む</h1></header>
      <div class="tabs2"><button data-act="stab" data-id="todo" aria-pressed="${savedTab === 'todo'}">これから</button><button data-act="stab" data-id="done" aria-pressed="${savedTab === 'done'}">読んだ</button></div>
      <nav class="chips" style="padding-top:12px"><button class="chip" data-act="quick" aria-pressed="${quick}">5分以内</button></nav>
      <div class="feed">${ids.map(i => line(by[i], `<span class="meta">約${by[i].m}分</span>`)).join('') || `<div class="empty">${savedTab === 'todo' ? 'ホームで記事を右へ動かすか、長押しのメニューから保存できます。' : '読んだ記事はまだありません。'}</div>`}</div>`;
    bindRows(v);
  }

  // ---- ソース ----
  function drawSources() {
    const v = $('#sources');
    v.innerHTML = `<header class="top"><h1>ソース</h1>${ib('plus', 'ソースを追加', 'push', 'addsrc')}</header>
      <div style="padding:0 16px 24px">${S.srcs.map(k => SRC[k]).map((s, i) => `<div class="src">${fav(S.srcs[i])}<div class="txt"><b>${esc(s.n)}</b><small class="${s.err ? 'err' : ''}">${s.err ? '取得できませんでした' : S.added.includes(S.srcs[i]) ? 'いま追加しました' : '8分前に更新'}</small></div>${s.err ? `<button class="sbtn" data-act="retry" data-id="${S.srcs[i]}">再試行</button>` : ''}</div>`).join('')}</div>`;
  }

  // ---- 画面の切り替え ----
  let view = 'home';
  function go(v) {
    view = v; $$('.view').forEach(x => x.classList.toggle('on', x.id === v));
    $$('#nav button').forEach(b => b.dataset.view === v ? b.setAttribute('aria-current', 'page') : b.removeAttribute('aria-current'));
    redraw();
  }
  const redraw = () => ({ home: drawHome, saved: drawSaved, sources: drawSources })[view]();
  const pushes = [];
  function push(id) { const el = $('#' + id); ({ search: drawSearch, settings: drawSettings, addsrc: drawAdd })[id](); requestAnimationFrame(() => el.classList.add('on')); pushes.push(id); if (id === 'search') setTimeout(() => $('#search input')?.focus(), 340); }
  function pop() { const id = pushes.pop(); if (id) $('#' + id).classList.remove('on'); redraw(); }

  // ---- スナックバー ----
  let snackT, undoF = null;
  const snackEl = $('#snack');
  function snack(t, undo) { undoF = undo || null; $('span', snackEl).textContent = t; $('button', snackEl).hidden = !undo; snackEl.classList.add('on'); clearTimeout(snackT); snackT = setTimeout(() => snackEl.classList.remove('on'), 3400); }
  $('button', snackEl).onclick = () => { snackEl.classList.remove('on'); undoF?.(); undoF = null; };

  // ---- 保存と既読 ----
  function setSaved(id, on) { S.saved = S.saved.filter(x => x !== id); if (on) S.saved.unshift(id); keep(); }
  function setRead(id, on) { S.read = S.read.filter(x => x !== id); if (on) S.read.push(id); if (on && S.saved.includes(id) && !S.done.includes(id)) S.done.push(id); if (!on) S.done = S.done.filter(x => x !== id); keep(); }
  const refresh = () => { redraw(); if (pushes.includes('search')) runSearch(true); };

  // ---- 記事を開く（Custom Tabs の代わり） ----
  const tabEl = $('#tab');
  function openArticle(id) {
    const a = by[id], s = SRC[a.s];
    tabEl.innerHTML = `<header>${ib('close', '閉じる', 'closetab')}<div class="t"><b>${esc(a.t)}</b><span>${ic('lock', 11, 2.4).replace('class="ic"', 'class="ic" style="display:inline;vertical-align:-1px"')} ${s.d}</span></div>${ib('share', '共有', 'tshare', id)}${ib('dots', 'ブラウザのメニュー', 'tmore')}</header>
      <div class="body"><span class="lab">試作では元のサイトの代わりにこの画面を出します</span><h1>${esc(a.t)}</h1><p>${esc(a.sum)}</p>${'<div class="ghost"></div>'.repeat(3)}<div class="ghost" style="width:60%"></div><p style="font-size:13px">アプリでは、Android の Custom Tabs で ${s.d} の記事をそのまま開きます。左上の × で閉じると、一覧の同じ位置に戻り、この記事は既読になります。</p>${'<div class="ghost"></div>'.repeat(4)}</div>`;
    tabEl.dataset.id = id;
    requestAnimationFrame(() => tabEl.classList.add('on'));
    setTimeout(() => $('.ib', tabEl).focus(), 360);
  }
  function closeTab() {
    const id = tabEl.dataset.id; tabEl.classList.remove('on');
    if (!id) return; tabEl.dataset.id = '';
    const was = S.read.includes(id); setRead(id, true); refresh();
    setTimeout(() => {
      if (S.hint < 3) { S.hint++; keep(); snack('長押しで、保存や共有のメニューが出ます'); }
      else if (!was) snack('既読にしました', () => { setRead(id, false); refresh(); });
      $(`[data-id="${id}"]`)?.focus({ preventScroll: true });
    }, 300);
  }

  // ---- 長押しのメニュー ----
  const scrim = $('.scrim'), menu = $('#menu');
  function openMenu(id) {
    const a = by[id], sv = S.saved.includes(id), rd = S.read.includes(id);
    menu.innerHTML = `<div class="grab"></div><div class="head">${a.k ? pic(a.k) : ''}<b>${esc(a.t)}</b></div>
      ${[[sv ? 'あとで読むから外す' : 'あとで読む', 'save', 'msave'], ['Claudeで話す', 'spark', 'mclaude'], ['共有', 'share', 'mshare'], ['ブラウザで開く', 'open', 'mbrowser'], [`${SRC[a.s].n} の記事だけ見る`, 'filter', 'monly'], [rd ? '未読に戻す' : '既読にする', 'check', 'mread']]
        .map(([t, i, act]) => `<button class="mi" data-act="${act}" data-id="${id}">${ic(i)}<span>${esc(t)}</span></button>`).join('')}`;
    scrim.classList.add('on'); menu.classList.add('on'); navigator.vibrate?.(12);
    setTimeout(() => $('.mi', menu).focus(), 300);
  }
  function closeMenu() { scrim.classList.remove('on'); menu.classList.remove('on'); }
  scrim.onclick = closeMenu;

  // ---- 行の操作: 押す・長押し・左右に動かす ----
  function bindRows(root) {
    $$('.row', root).forEach(row => {
      const f = $('.face', row), uL = $('.under.l', row), uR = $('.under.r', row), id = row.dataset.id;
      let x0, y0, dx = 0, mode = null, lp, moved = false;
      row.onpointerdown = e => {
        if (e.button) return; x0 = e.clientX; y0 = e.clientY; dx = 0; mode = null; moved = false;
        lp = setTimeout(() => { mode = 'menu'; openMenu(id); }, 480);
      };
      row.onpointermove = e => {
        if (x0 == null || mode === 'menu') return;
        const ddx = e.clientX - x0, ddy = e.clientY - y0;
        if (!mode && Math.hypot(ddx, ddy) > 8) { clearTimeout(lp); moved = true; const r = app.getBoundingClientRect(); mode = Math.abs(ddx) > Math.abs(ddy) * 1.2 && x0 - r.left > 24 && r.right - x0 > 24 ? 'swipe' : 'scroll'; if (mode === 'swipe') row.setPointerCapture(e.pointerId); }
        if (mode !== 'swipe') return;
        dx = ddx; const W = row.offsetWidth, lim = Math.min(110, W * .42), m = Math.abs(dx) < lim ? dx : Math.sign(dx) * (lim + (Math.abs(dx) - lim) * .3);
        f.style.transition = 'none'; f.style.transform = `translateX(${m}px)`;
        const hit = Math.abs(dx) >= lim; uL.style.opacity = dx > 0 ? (hit ? 1 : .5) : 0; uR.style.opacity = dx < 0 ? (hit ? 1 : .5) : 0;
        (dx > 0 ? uL : uR).style.color = hit ? 'var(--acc)' : '';
        uL.textContent = S.saved.includes(id) ? '保存を外す' : '保存'; uR.textContent = S.read.includes(id) ? '未読に戻す' : '既読';
      };
      const end = () => {
        clearTimeout(lp); if (x0 == null) return; x0 = null;
        if (mode === 'swipe') {
          const lim = Math.min(110, row.offsetWidth * .42);
          f.style.transition = 'transform .28s cubic-bezier(.25,1.4,.45,1)'; f.style.transform = ''; uL.style.opacity = uR.style.opacity = 0;
          if (Math.abs(dx) >= lim) setTimeout(() => dx > 0 ? toggleSave(id) : toggleRead(id), 200);
        }
      };
      row.onpointerup = end; row.onpointercancel = () => { mode = mode === 'swipe' ? 'swipe' : null; dx = mode === 'swipe' ? 0 : dx; end(); };
      row.onclick = e => { if (moved || mode === 'menu') { e.preventDefault(); return; } openArticle(id); };
      row.oncontextmenu = e => e.preventDefault();
      row.onkeydown = e => { if (e.key === 'Enter') openArticle(id); if (e.key === 'ContextMenu' || (e.shiftKey && e.key === 'F10')) { e.preventDefault(); openMenu(id); } };
    });
  }
  function toggleSave(id) { const on = !S.saved.includes(id); setSaved(id, on); refresh(); snack(on ? 'あとで読むに入れました' : 'あとで読むから外しました', () => { setSaved(id, !on); refresh(); }); }
  function toggleRead(id) { const on = !S.read.includes(id); setRead(id, on); refresh(); snack(on ? '既読にしました' : '未読に戻しました', () => { setRead(id, !on); refresh(); }); }

  // ---- 引いて更新 ----
  { const v = $('#home'); let y0 = null, d = 0;
    v.addEventListener('touchstart', e => { y0 = v.scrollTop <= 0 ? e.touches[0].clientY : null; d = 0; }, { passive: true });
    v.addEventListener('touchmove', e => { if (y0 == null) return; d = Math.max(0, e.touches[0].clientY - y0); const p = $('.ptr', v); if (p) p.style.height = Math.min(64, d * .5) + 'px'; }, { passive: true });
    v.addEventListener('touchend', () => { if (y0 == null) return; y0 = null; const p = $('.ptr', v); if (d * .5 >= 56) pull(); else if (p) { p.style.transition = 'height .2s'; p.style.height = '0'; } });
  }
  function pull() {
    const p = $('.ptr', $('#home')); if (p) { p.style.transition = 'height .2s'; p.style.height = '52px'; }
    setTimeout(() => {
      const nw = FRESH.filter(a => !S.order.includes(a.id));
      if (nw.length) { S.order = [...nw.map(a => a.id), ...S.order]; keep(); drawHome(false); $('#home').scrollTop = 0; snack(`新しい記事が${nw.length}件届きました`); }
      else { if (p) p.style.height = '0'; snack('新しい記事はありませんでした'); }
    }, 1100);
  }

  // ---- 探す ----
  let sMode = 'art', sQ = '', sRun = 0;
  const SUG = { art: ['Compose のビルド', 'CI を速く', 'エージェント', 'SQLite'], feed: ['Kotlin の個人ブログ', 'Rust の日本語ブログ', 'Android のリリースノート', 'デザインシステム'] };
  function drawSearch() {
    const el = $('#search');
    const aiOff = !S.set.ai, webOff = !S.set.web;
    el.innerHTML = `<header>${ib('back', '戻る', 'pop')}<h1>探す</h1></header><main>
      <div class="seg" role="group" aria-label="探す場所"><button data-act="smode" data-id="art" aria-pressed="${sMode === 'art'}">届いた記事から</button><button data-act="smode" data-id="feed" aria-pressed="${sMode === 'feed'}">新しいフィードを</button></div>
      <form class="q" data-act="sform"><input type="search" enterkeyhint="search" placeholder="${sMode === 'art' ? '例：Compose のビルドを速くしたい' : '例：Kotlin を書いている人の個人ブログ'}" value="${esc(sQ)}" aria-label="探す言葉"><button type="submit">探す</button></form>
      <p class="hint">${sMode === 'art' ? (aiOff ? 'AIはオフです。言葉を含む記事を新しい順に出します。' : 'まず言葉で絞り、Claudeが近い順に並べて、選んだ理由を添えます。') : (aiOff || webOff ? 'ウェブで探すのはオフです。設定でオンにすると使えます。' : 'Claudeがウェブで探した候補を、アプリが実際に読めるか確かめてから出します。')}</p>
      <div class="sugs">${SUG[sMode].map(s => `<button class="chip" data-act="sug" data-id="${esc(s)}">${esc(s)}</button>`).join('')}</div>
      <div class="out"></div></main>`;
    $('form', el).onsubmit = e => { e.preventDefault(); sQ = $('input', el).value.trim(); runSearch(); };
    if (sQ) runSearch(true);
  }
  // 届いた記事から: 言葉ごとに題名・要約・ソース名を見て絞る（設計書2章の LIKE と同じ考え方）
  const WORDS = { 'ビルド': ['ビルド', 'Gradle', 'キャッシュ', 'Compose'], 'CI': ['CI', 'Actions', 'キャッシュ', 'Gradle'], 'エージェント': ['エージェント', 'AI', 'ツール', 'README', 'ログ'], 'SQLite': ['SQLite', 'Room', 'SQLDelight', 'WAL'], '速く': ['速', '待ち時間', 'キャッシュ', '半分'] };
  const WHY = { kotlin: 'Compose の組み立て直しを減らす話で、いちばん近い', gradle: 'ビルドのキャッシュを CI で効かせる手順', gha: 'CI の待ち時間を減らした順番が具体的', claude: 'エージェントに渡す道具の考え方そのもの', readme: 'エージェント向けの約束ごとの書き方', logs: 'エージェントに渡す前にログを短くする話', agentci: 'CI の失敗をエージェントに任せる線引き', room: 'SQLite の上の Room から移した経験談', wal: 'SQLite の書き込みの仕組みを図で説明', cfrss: '小さな構成で配る話で、言葉が少し重なる', edge: '待ち時間を分ける考え方が近い' };
  function localHits(q) {
    const toks = q.split(/[\s　]+/).filter(Boolean);
    const words = toks.flatMap(t => Object.entries(WORDS).filter(([k]) => t.includes(k) || k.includes(t)).flatMap(([, w]) => w).concat([t]));
    const pool = S.order.map(i => by[i]);
    return pool.map(a => { const hay = `${a.t} ${a.sum} ${SRC[a.s].n}`.toLowerCase(); const n = words.filter(w => hay.includes(w.toLowerCase())).length; return [a, n]; }).filter(([, n]) => n > 0);
  }
  const CANDS = {
    kotlin: [['Kotlin で遊ぶ日々', 'https://example-kotlin-days.dev/', 'https://example-kotlin-days.dev/feed.xml', 'Compose と Kotlin の小ネタを週に2回ほど書いている個人ブログ'], ['Android Weekly JP（試作の見本）', 'https://example-aweekly.jp/', 'https://example-aweekly.jp/atom.xml', 'Android の話題を毎週まとめている'], ['とあるアプリ開発者のメモ', 'https://example-appmemo.net/', 'https://example-appmemo.net/rss', 'Kotlin の移行記事が多い']],
    rust: [['Rust のある暮らし', 'https://example-rustlife.dev/', 'https://example-rustlife.dev/index.xml', '日本語で Rust の入門と実務の話を書いている'], ['低レイヤの散歩道', 'https://example-lowlevel.jp/', 'https://example-lowlevel.jp/feed', 'Rust と OS の話が中心'], ['週刊 Rust 日本語版（試作の見本）', 'https://example-rust-weekly.jp/', 'https://example-rust-weekly.jp/rss.xml', 'This Week in Rust の日本語訳']],
    def: [['テックブログ集（試作の見本）', 'https://example-techblogs.jp/', 'https://example-techblogs.jp/feed.xml', '言葉に合う記事を出しているブログ'], ['開発者の雑記帳', 'https://example-devnote.dev/', 'https://example-devnote.dev/atom.xml', '同じ分野の個人ブログ'], ['リリースノート置き場', 'https://example-releases.dev/', 'https://example-releases.dev/rss', '公式のリリースノートをまとめている']],
  };
  function runSearch(silent) {
    const out = $('#search .out'); if (!out) return;
    const q = sQ, run = ++sRun;
    if (!q) { out.innerHTML = ''; return; }
    if (sMode === 'art') {
      const hits = localHits(q), aiOn = S.set.ai;
      const show = (list, ai) => { out.innerHTML = `<div class="state">${ai ? ic('spark', 16) + `届いた記事から ${hits.length}件に絞り、Claudeが近い順に並べました` : `「${esc(q)}」を含む記事 ${list.length}件（新しい順）`}</div><div class="res">${list.map(a => line(a, ai ? `<span class="why"><b>${ic('spark', 14)}</b><span>${esc(WHY[a.id] || '言葉が題名と要約に入っている')}</span></span>` : '')).join('') || '<div class="empty">合う記事はありませんでした。言葉を変えるか、「新しいフィードを」で探せます。</div>'}</div>`; bindRows(out); };
      if (!hits.length) return show([], false);
      if (!aiOn) return show(hits.sort((x, y) => x[0].i - y[0].i).map(([a]) => a), false);
      if (silent) return show(hits.sort((x, y) => y[1] - x[1] || x[0].i - y[0].i).slice(0, 8).map(([a]) => a), true);
      out.innerHTML = `<div class="state"><i class="spin"></i>届いた記事から ${hits.length}件に絞りました。Claudeが並べています</div>`;
      setTimeout(() => { if (run === sRun) show(hits.sort((x, y) => y[1] - x[1] || x[0].i - y[0].i).slice(0, 8).map(([a]) => a), true); }, 900);
    } else {
      if (!S.set.ai || !S.set.web) { out.innerHTML = `<div class="state"></div><p class="note">ウェブで探すのは設定でオフになっています。サイトのURLが分かっていれば、ソースの「＋」から直接追加できます。</p>`; return; }
      const key = /kotlin|android|コトリン/i.test(q) ? 'kotlin' : /rust/i.test(q) ? 'rust' : 'def';
      const list = CANDS[key];
      const show = () => { out.innerHTML = `<div class="state">${ic('spark', 16)}読めると確かめた ${list.length}件です。1件は読めなかったので外しました</div><div class="res">${list.map(([n, site, feed, why], i) => { const id = `${key}-${i}`, on = S.added.includes(id); return `<div class="cand">${`<span class="fav" style="width:36px;height:36px;border-radius:9px;line-height:36px;font-size:15px;background:${['#7A6BB8', '#4F8FC9', '#6E9E4A'][i]}">${n[0]}</span>`}<div class="txt"><h3>${esc(n)}</h3><p>${esc(site.replace('https://', '').replace(/\/$/, ''))}・直近30日で8件</p><span class="why"><b>${ic('spark', 14)}</b><span>${esc(why)}</span></span></div><button class="addb" data-act="addcand" data-id="${id}" data-n="${esc(n)}" aria-pressed="${on}">${on ? '追加済み' : '追加'}</button></div>`; }).join('')}</div><p class="note" style="margin-bottom:24px">試作の候補は見本です。アプリでは、Claudeがウェブで見つけたフィードを1件ずつ読み、記事が取れたものだけを出します。</p>`; };
      if (silent) return show();
      out.innerHTML = `<div class="state"><i class="spin"></i>Claudeがウェブで探しています</div>`;
      setTimeout(() => { if (run !== sRun) return; out.innerHTML = `<div class="state"><i class="spin"></i>4件見つかりました。読めるか確かめています</div>`; setTimeout(() => run === sRun && show(), 900); }, 1000);
    }
  }

  // ---- 設定 ----
  const swRow = (id, t, on, sub = '') => `<button class="setrow" role="switch" aria-checked="${on}" data-act="sw" data-id="${id}"><span class="l">${t}${sub ? `<small>${sub}</small>` : ''}</span><span class="sw"><i></i></span></button>`;
  const cyRow = (id, t, v) => `<button class="setrow" data-act="cy" data-id="${id}"><span class="l">${t}</span><span class="v">${v}</span></button>`;
  const MODE = { system: '端末に合わせる', light: 'ライト', dark: 'ダーク' }, FS = { 0.9: '小さめ', 1: '標準', 1.15: '大きめ' }, EV = { 15: '15分ごと', 60: '1時間ごと', 180: '3時間ごと' };
  function drawSettings() {
    $('#settings').innerHTML = `<header>${ib('back', '戻る', 'pop')}<h1>設定</h1></header><main style="padding:0 16px 32px">
      <div class="sec">見た目</div>${cyRow('mode', 'テーマ', MODE[S.set.mode])}${cyRow('fs', '文字の大きさ', FS[S.set.fs])}
      <div class="sec">取得</div>${cyRow('every', '更新の間隔', EV[S.set.every])}${swRow('wifi', 'Wi-Fiのときだけ取得する', S.set.wifi, '記事ページの画像を取りに行くときも同じです')}
      <div class="sec">AI（Claude）</div>${swRow('ai', '探すときにClaudeを使う', S.set.ai, 'オフでも、言葉で絞って新しい順に出します')}${swRow('web', '新しいフィードをウェブで探す', S.set.web && S.set.ai, '呼び出しの費用が増えます')}
      <button class="setrow" data-act="soon"><span class="l">APIキー<small>入力済み（試作）</small></span></button>
      <div class="sec">そのほか</div><button class="setrow" data-act="hintreset"><span class="l">長押しのヒントをもう一度出す</span></button><button class="setrow" data-act="soon"><span class="l">OPMLの読み込み・書き出し</span></button><button class="setrow" data-act="reset"><span class="l">試作の状態を最初に戻す</span></button></main>`;
  }
  const CY = { mode: ['system', 'light', 'dark'], fs: [1, 1.15, 0.9], every: [60, 180, 15] };

  // ---- ソースを追加 ----
  function drawAdd(found) {
    $('#addsrc').innerHTML = `<header>${ib('back', '戻る', 'pop')}<h1>ソースを追加</h1></header><main style="padding:20px 16px 32px">
      <label for="url" style="display:block;font-size:17px;font-weight:700;margin-bottom:10px">サイトのURLを貼ると、フィードを探します</label>
      <form class="q" data-act="uform" style="margin:0"><input id="url" type="url" inputmode="url" placeholder="https://" autocomplete="off"><button type="submit">探す</button></form>
      <div aria-live="polite">${found ? `<div class="cand" style="margin-top:16px"><span class="fav" style="width:36px;height:36px;border-radius:9px;line-height:36px;font-size:15px;background:#5B7C99">${esc(found[0].toUpperCase())}</span><div class="txt"><h3>${esc(found)}</h3><p>フィードが見つかりました・直近30日で12件</p></div><button class="addb" data-act="soon">追加</button></div>` : ''}</div>
      <p class="hint" style="margin:18px 0 0">名前しか分からないときは、探す画面の「新しいフィードを」でClaudeに探してもらえます。</p>
      <button class="chip" data-act="tofeed" style="margin-top:12px">${ic('spark', 16)}新しいフィードをAIで探す</button></main>`;
    $('#addsrc form').onsubmit = e => { e.preventDefault(); const u = $('#url').value.trim(); if (!u) return; let h = u; try { h = new URL(u.startsWith('http') ? u : 'https://' + u).hostname; } catch (e) {} drawAdd(h); };
  }

  // ---- 押されたときの振り分け ----
  app.addEventListener('click', e => {
    const b = e.target.closest('[data-act]'); if (!b || b.tagName === 'FORM') return;
    const act = b.dataset.act, id = b.dataset.id;
    const H = {
      push: () => push(id), pop, cat: () => { cat = id; drawHome(); }, unonly: () => { only = null; drawHome(false); },
      stab: () => { savedTab = id; drawSaved(); }, quick: () => { quick = !quick; drawSaved(); },
      closetab: closeTab, tshare: () => snack('アプリでは端末の共有シートが開きます'), tmore: () => snack('ここはCustom Tabsのメニューです'),
      msave: () => { closeMenu(); toggleSave(id); }, mread: () => { closeMenu(); toggleRead(id); },
      mclaude: () => { closeMenu(); snack('題名とURLをClaudeアプリに渡します（試作）'); },
      mshare: () => { closeMenu(); const a = by[id]; navigator.share ? navigator.share({ title: a.t, text: a.t }).catch(() => {}) : snack('アプリでは端末の共有シートが開きます'); },
      mbrowser: () => { closeMenu(); snack(`${SRC[by[id].s].d} をブラウザで開きます（試作）`); },
      monly: () => { closeMenu(); only = by[id].s; while (pushes.length) pop(); go('home'); $('#home').scrollTop = 0; },
      smode: () => { sMode = id; drawSearch(); }, sug: () => { sQ = id; const i = $('#search input'); if (i) i.value = id; runSearch(); },
      addcand: () => { const on = !S.added.includes(id); S.added = S.added.filter(x => x !== id); if (on) S.added.push(id); keep(); b.setAttribute('aria-pressed', on); b.textContent = on ? '追加済み' : '追加'; snack(on ? `${b.dataset.n} を追加しました（試作）` : '追加をやめました'); },
      sw: () => { if (id === 'web' && !S.set.ai) return snack('先に「探すときにClaudeを使う」をオンにしてください'); S.set[id] = !S.set[id]; keep(); drawSettings(); },
      cy: () => { const l = CY[id], i = l.indexOf(S.set[id]); S.set[id] = l[(i + 1) % l.length]; keep(); paint(); drawSettings(); },
      hintreset: () => { S.hint = 0; keep(); snack('次に記事を閉じたとき、ヒントが出ます'); },
      reset: () => { localStorage.removeItem(KEY); S = fresh(); cat = 'すべて'; only = null; paint(); while (pushes.length) pop(); go('home'); snack('最初の状態に戻しました'); },
      retry: () => snack('取得できませんでした。サイトが応答していません（試作）'),
      tofeed: () => { pop(); sMode = 'feed'; push('search'); }, soon: () => snack('試作ではここまでです'),
    };
    if (H[act]) { e.preventDefault(); H[act](); }
  });
  $$('#nav button').forEach(b => b.onclick = () => { while (pushes.length) pop(); go(b.dataset.view); });
  document.addEventListener('keydown', e => { if (e.key !== 'Escape') return; if (menu.classList.contains('on')) closeMenu(); else if (tabEl.classList.contains('on')) closeTab(); else if (pushes.length) pop(); });
  // Android の戻る操作の代わり（ブラウザの戻る）
  history.pushState(null, ''); addEventListener('popstate', () => { if (menu.classList.contains('on')) closeMenu(); else if (tabEl.classList.contains('on')) closeTab(); else if (pushes.length) pop(); history.pushState(null, ''); });

  paint(); go('home');
}

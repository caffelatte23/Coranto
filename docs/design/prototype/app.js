// Coranto プロトタイプの動き。画面の見た目は ui.js にある。
{
  const U = window.UI, $ = (s, r = document) => r.querySelector(s), $$ = (s, r = document) => [...r.querySelectorAll(s)];
  const app = $('#app'), shade = $('.shade'), snackEl = $('#snack'), calm = matchMedia('(prefers-reduced-motion:reduce)'), nightQ = matchMedia('(prefers-color-scheme:dark)');
  // 動きの共通の値。開くときはゆっくり止まり、閉じるときは短く、指を離したあとは少しだけ行き過ぎる
  const OUT = 'cubic-bezier(.05,.7,.1,1)', IN = 'cubic-bezier(.3,0,.8,.15)', SPRING = 'cubic-bezier(.25,1.45,.45,1)';
  const ms = t => calm.matches ? 1 : t, wait = t => new Promise(r => setTimeout(r, ms(t)));
  const anim = (el, kf, t, easing = OUT, delay = 0, fill = 'backwards') => el.animate(kf, { duration: ms(t), easing, delay: ms(delay) - (calm.matches ? 1 : 0), fill });
  const done = a => a.finished.catch(() => {});

  // ---- 状態 ----
  const KEY = 'coranto-proto-1';
  const fresh = () => ({ set: { ...U.DEF }, started: false, topics: ['Android', 'Web', 'AI'], read: [], saved: ['rss', 'gradle', 'room', 'play', 'wal', 'perf'], done: [], view: 'home', cat: 'トップ', tab: 'todo', printed: false, srcs: U.SOURCES, added: [], url: '', hint: false });
  let S = fresh();
  try { const o = JSON.parse(localStorage.getItem(KEY)); if (o) S = { ...S, ...o, set: { ...S.set, ...o.set } }; if (!U.THEMES[S.set.theme]) S.set.theme = 'std'; for (const k of ['saved', 'read', 'done']) S[k] = S[k].filter(i => i !== 'memo'); if (S.set.notify === 'AIからのメモだけ') S.set.notify = U.DEF.notify; } catch (e) {}
  const keep = () => { try { localStorage.setItem(KEY, JSON.stringify(S)); } catch (e) {} };
  const pages = []; // 開いている画面。{el, kind, id, from}
  let busy = false, undo = null, dragged = false;
  const guard = f => async (...x) => { if (busy) return; busy = true; try { await f(...x); } finally { busy = false; } };

  // ---- テーマ ----
  const isNight = () => { const t = document.documentElement.dataset.theme; return t ? t === 'dark' : nightQ.matches; };
  function paint() {
    const k = S.set.auto && isNight() ? 'dark' : S.set.theme, t = U.THEMES[k], st = document.documentElement.style;
    for (const n in t) if (n !== 'name' && n !== 'note') st.setProperty('--' + n, t[n]);
    st.setProperty('--fs', { 標準: 1, 大きめ: 1.15, 小さめ: .9 }[S.set.size]);
  }
  nightQ.addEventListener('change', paint);
  new MutationObserver(paint).observe(document.documentElement, { attributes: true, attributeFilter: ['data-theme'] });
  async function reveal(x, y, change) {
    if (!document.startViewTransition || calm.matches) return change();
    const vt = document.startViewTransition(change);
    try { await vt.ready; } catch (e) { return; }
    const R = Math.hypot(Math.max(x, innerWidth - x), Math.max(y, innerHeight - y));
    document.documentElement.animate({ clipPath: [`circle(0px at ${x}px ${y}px)`, `circle(${R}px at ${x}px ${y}px)`] }, { duration: 400, easing: 'cubic-bezier(.4,0,.1,1)', pseudoElement: '::view-transition-new(root)' });
    await vt.finished.catch(() => {});
  }

  // ---- 3つの基本画面 ----
  const five = () => S.saved.filter(i => !U.byId[i].memo && U.byId[i].m <= 5 && !U.ALL.includes(i)).slice(0, 5);
  const htmlOf = { home: () => U.home({ cat: S.cat, shelfIds: five(), digest: S.set.digest }), saved: () => U.saved({ tab: S.tab, ids: S.saved, done: S.done }), sources: () => U.sources({ list: S.srcs }) };
  const EXTRA = () => `<div class="extra" style="overflow:hidden"><div style="padding:0 16px 22px"><div style="border-top:3px solid ${U.v('ink')};padding-top:10px">${U.h('h2', 18, 'いま届いた記事')}</div>${U.front(U.pick(['shared', 'logs']), 1)}</div></div>`;
  function dress(root) {
    $$('.card', root).forEach(c => {
      const id = c.dataset.id; const isRead = S.read.includes(id) && !c.closest('#saved'), note = $('.rd', c);
      if (isRead && !note) { const n = document.createElement('i'); n.className = 'rd'; n.textContent = '　既読'; [...c.querySelectorAll('span')].at(-1).append(n); } else if (!isRead) note?.remove();
      const rib = $('.rib', c), on = S.saved.includes(id) && !c.closest('#saved') && !c.closest('.shelf');
      if (on && !rib) { const b = document.createElement('b'); b.className = 'rib'; c.append(b); if (root !== c.closest('.view') || root.dataset.live) anim(b, { transform: ['translateY(-26px)', 'none'] }, 320, SPRING); }
      if (!on && rib) rib.remove();
    });
  }
  function draw(v) {
    const el = $('#' + v), y = el.scrollTop; delete el.dataset.live;
    el.innerHTML = htmlOf[v]();
    if (v === 'home') { $('.press', el).innerHTML = '<div><span class="ln"><i></i><i></i><i></i></span><span class="msg"></span></div>'; if (S.printed && S.cat === 'トップ') $('.feed', el).insertAdjacentHTML('afterbegin', EXTRA()); }
    dress(el); el.dataset.live = 1; el.scrollTop = y;
  }
  const drawNav = () => { $('#nav').innerHTML = U.nav(S.view); };
  const slideBar = (from, el) => { const b = $('.bar', el); if (!from || !b) return; const to = b.getBoundingClientRect(); if (to.width) anim(b, { transform: [`translateX(${from.left + from.width / 2 - to.left - to.width / 2}px) scaleX(${from.width / to.width})`, 'none'] }, 200); };
  // 画面の切り替え。中身はすぐ見せて、向きだけ伝える
  const settle = (el, dx = 0, dy = 0) => anim(el, { opacity: [.3, 1], transform: [`translate(${dx}px,${dy}px)`, 'none'] }, 150);
  // 記事を1つずつ組んでいく。最初に開いたときだけ使う
  const compose = (root, base = 0) => { const box = app.getBoundingClientRect(); $$('.card,.shelf,.src', root).filter(c => { const r = c.getBoundingClientRect(); return r.top < box.bottom && r.bottom > box.top && !(c.matches('.card') && c.closest('.shelf')); }).forEach((c, i) => { anim(c, { clipPath: ['inset(0 0 100% 0)', 'inset(0 0 0% 0)'], transform: ['translateY(22px)', 'none'] }, 300, OUT, base + i * 28); }); };
  async function go(v) {
    if (v === S.view) return $('#' + v).scrollTo({ top: 0, behavior: calm.matches ? 'auto' : 'smooth' });
    const old = $('#' + S.view), nw = $('#' + v), from = $('#nav .bar').getBoundingClientRect();
    snackEl.classList.remove('on'); S.view = v; keep(); draw(v); drawNav(); slideBar(from, $('#nav'));
    nw.classList.add('on'); nw.scrollTop = v === 'home' ? nw.scrollTop : 0; nw.style.zIndex = 1;
    settle(nw, 0, 6); await wait(150); if (S.view !== v) return; old.classList.remove('on'); nw.style.zIndex = '';
  }

  // ---- 下に出る知らせ ----
  let snackT;
  function snack(txt, back) { undo = back || null; $('span', snackEl).textContent = txt; $('button', snackEl).hidden = !back; snackEl.style.bottom = pages.length ? '84px' : ''; snackEl.classList.add('on'); clearTimeout(snackT); snackT = setTimeout(() => snackEl.classList.remove('on'), 3600); }

  // ---- 保存と既読 ----
  const refresh = () => { ['home', 'saved'].forEach(v => dress($('#' + v))); };
  function setSaved(id, on) { S.saved = S.saved.filter(x => x !== id); if (on) { S.saved.unshift(id); S.done = S.done.filter(x => x !== id); } keep(); refresh(); }
  function setRead(id, on) {
    if (id === 'memo') return; // 今日のまとめは記事ではないので、既読も保存もない
    S.read = S.read.filter(x => x !== id); if (on) S.read.push(id);
    if (on && S.saved.includes(id)) { S.saved = S.saved.filter(x => x !== id); S.done = [id, ...S.done.filter(x => x !== id)]; }
    keep(); refresh();
  }
  const snapshot = () => { const o = JSON.stringify([S.saved, S.read, S.done]); return () => { [S.saved, S.read, S.done] = JSON.parse(o); keep(); draw(S.view); }; };
  // 保存した記事が「あとで読む」へ飛んでいく
  function fly(card) {
    if (calm.matches) return;
    const A = app.getBoundingClientRect(), r = card.getBoundingClientRect(), n = $('#nav [data-id=saved]').getBoundingClientRect(), g = ($('.art', card) || card).cloneNode(true), src = ($('.art', card) || card).getBoundingClientRect();
    g.removeAttribute('data-act'); Object.assign(g.style, { position: 'absolute', left: src.left - A.left + 'px', top: src.top - A.top + 'px', width: src.width + 'px', height: src.height + 'px', margin: 0, zIndex: 25, pointerEvents: 'none', transformOrigin: '50% 50%' }); app.append(g);
    const dx = n.left + n.width / 2 - src.left - src.width / 2, dy = n.top + n.height / 2 - src.top - src.height / 2;
    done(anim(g, [{ transform: 'none', opacity: 1 }, { transform: `translate(${dx * .35}px,${dy * .2 - 40}px) scale(.55)`, opacity: 1, offset: .4 }, { transform: `translate(${dx}px,${dy}px) scale(.06)`, opacity: .9 }], 560, 'cubic-bezier(.45,0,.4,1)')).then(() => { g.remove(); anim($('#nav [data-id=saved]'), { transform: ['none', 'translateY(-7px)', 'none'] }, 320, 'ease-out'); });
  }
  async function vanish(card) { // あとで読むから抜けるとき
    const box = card.parentElement; await done(anim(card, { opacity: [1, 0], transform: [card.style.transform || 'none', 'translateX(-60%)'] }, 200, IN)); const y = box.closest('.view').scrollTop; draw('saved'); $('#saved').scrollTop = y; settle($('#saved .feed'), 0, 6);
  }

  // ---- 記事を左右に動かす ----
  let sw = null;
  app.addEventListener('pointerdown', e => {
    dragged = false; if (e.button || busy) return;
    const card = e.target.closest('.view .card'); if (card && !card.closest('.rail') && card.dataset.id !== 'memo') sw = { card, x: e.clientX, y: e.clientY, id: card.dataset.id, inSaved: !!card.closest('#saved'), pid: e.pointerId };
  });
  app.addEventListener('pointermove', e => {
    if (!sw || e.pointerId !== sw.pid) return;
    const dx = e.clientX - sw.x, dy = e.clientY - sw.y, c = sw.card;
    if (!sw.on) {
      if (Math.abs(dy) > 10 && Math.abs(dy) > Math.abs(dx)) { sw = null; return; }
      if (Math.abs(dx) < 10) return;
      sw.on = dragged = true; try { c.setPointerCapture(e.pointerId); } catch (_) {}
      const u = sw.u = document.createElement('div'); u.className = 'under';
      const p = c.parentElement; if (getComputedStyle(p).position === 'static') p.style.position = 'relative';
      Object.assign(u.style, { left: c.offsetLeft + 'px', top: c.offsetTop + 'px', width: c.offsetWidth + 'px', height: c.offsetHeight + 'px' }); p.insertBefore(u, c); c.style.zIndex = 1; c.style.background = c.style.background || 'var(--bg)';
    }
    const W = c.offsetWidth, lim = Math.min(110, W * .42), m = Math.abs(dx) < lim ? dx : Math.sign(dx) * (lim + (Math.abs(dx) - lim) * .3), hit = Math.abs(dx) >= lim, r = dx > 0;
    const label = r ? (sw.inSaved ? '読んだ' : S.saved.includes(sw.id) ? '保存をやめる' : '保存') : (sw.inSaved ? '外す' : S.read.includes(sw.id) ? '未読に戻す' : '既読');
    Object.assign(sw.u.style, { justifyContent: r ? 'flex-start' : 'flex-end', background: hit ? (r ? 'var(--co)' : 'var(--ink)') : 'var(--band)', color: hit ? (r ? U.T : 'var(--bg)') : 'var(--mut)' });
    if (sw.label !== label || sw.hit !== hit) { sw.u.innerHTML = `<span style="writing-mode:${W < 200 ? 'vertical-rl' : 'horizontal-tb'};letter-spacing:.04em">${label}</span>`; if (hit && !sw.hit) { anim(sw.u.firstChild, { transform: ['scale(1.35)', 'none'] }, 260, SPRING); navigator.vibrate?.(8); } sw.label = label; }
    sw.hit = hit; sw.r = r; c.style.transform = `translateX(${m}px)`;
  });
  const swEnd = cancel => async () => {
    const s = sw; sw = null; if (!s?.on) return;
    const c = s.card, t = c.style.transform, back = snapshot(), clean = () => { s.u.remove(); c.style.zIndex = ''; };
    setTimeout(() => dragged = false, 60);
    if (!cancel && s.hit && s.inSaved) {
      if (s.r) { S.saved = S.saved.filter(x => x !== s.id); S.done = [s.id, ...S.done.filter(x => x !== s.id)]; if (!S.read.includes(s.id)) S.read.push(s.id); } else { S.saved = S.saved.filter(x => x !== s.id); S.done = S.done.filter(x => x !== s.id); }
      keep(); await vanish(c); return snack(s.r ? '「読んだ」に移しました' : 'あとで読むから外しました', back);
    }
    c.style.transform = ''; done(anim(c, { transform: [t, 'none'] }, 380, SPRING)).then(clean);
    if (cancel || !s.hit) return;
    if (s.r) { const on = !S.saved.includes(s.id); if (on) fly(c); setSaved(s.id, on); snack(on ? 'あとで読むに保存しました' : '保存をやめました', back); }
    else { const on = !S.read.includes(s.id); setRead(s.id, on); snack(on ? '既読にしました' : '未読に戻しました', back); }
  };
  app.addEventListener('pointerup', swEnd(false)); app.addEventListener('pointercancel', swEnd(true));
  app.addEventListener('dragstart', e => e.preventDefault());

  // ---- 引いて更新 ----
  const home = $('#home'); let pull = null;
  const pressSet = d => { const p = $('.press', home); p.style.height = d + 'px'; $$('.ln i', p).forEach((n, i) => n.style.transform = `scaleX(${Math.max(0, Math.min(1, (d - 18 - i * 14) / 44))})`); $('.msg', p).textContent = d >= 84 ? '離すと刷り始めます' : '引いて新しい紙面を刷る'; };
  const pStart = (x, y) => { pull = !busy && !pages.length && home.scrollTop <= 0 ? { x, y } : null; };
  const pMove = (x, y, e) => { if (!pull) return; const dy = y - pull.y, dx = x - pull.x; if (!pull.on) { if (Math.abs(dx) > 8 && Math.abs(dx) > Math.abs(dy)) { pull = null; return; } if (dy < 6) { if (dy < -4) pull = null; return; } if (sw?.on) { pull = null; return; } pull.on = dragged = true; sw = null; } if (e.cancelable) e.preventDefault(); pull.d = Math.min(120, dy * .5); pressSet(pull.d); };
  const pEnd = () => { const p = pull; pull = null; if (!p?.on) return; setTimeout(() => dragged = false, 60); p.d >= 84 ? print() : (async () => { const el = $('.press', home), h0 = el.offsetHeight; el.style.height = 0; anim(el, { height: [h0 + 'px', '0px'] }, 260); })(); };
  home.addEventListener('touchstart', e => pStart(e.touches[0].clientX, e.touches[0].clientY), { passive: true });
  home.addEventListener('touchmove', e => pMove(e.touches[0].clientX, e.touches[0].clientY, e), { passive: false });
  home.addEventListener('touchend', pEnd); home.addEventListener('touchcancel', pEnd);
  home.addEventListener('mousedown', e => { if (!e.button) pStart(e.clientX, e.clientY); }); addEventListener('mousemove', e => pull && pMove(e.clientX, e.clientY, e)); addEventListener('mouseup', () => pull && pEnd());
  const print = guard(async () => {
    const p = $('.press', home), h0 = p.offsetHeight; p.style.height = '84px'; anim(p, { height: [h0 + 'px', '84px'] }, 200); $$('.ln i', p).forEach(n => n.style.transform = ''); p.classList.add('run'); $('.msg', p).textContent = '刷っています';
    await wait(1100); p.classList.remove('run');
    const shut = () => { p.style.height = 0; return done(anim(p, { height: ['84px', '0px'] }, 300)); };
    if (S.printed || S.cat !== 'トップ') { await shut(); return snack('新しい記事はまだありません'); }
    S.printed = true; keep(); $('.feed', home).insertAdjacentHTML('afterbegin', EXTRA()); const x = $('.extra', home), H = x.offsetHeight; dress(x);
    // 輪転機のように、少しずつ区切って送り出す
    const n = 9, kf = [...Array(n + 1)].flatMap((_, i) => { const q = H * i / n; return i === n ? [{ height: H + 'px', offset: 1 }] : [{ height: q + 'px', offset: i / n, easing: OUT }]; });
    anim(x, kf, 1150, 'linear'); anim(x.firstChild, kf.map(k => ({ transform: `translateY(${parseFloat(k.height) - H}px)`, offset: k.offset, easing: k.easing || OUT })), 1150, 'linear');
    await shut(); await wait(850); snack('2件届きました');
  });

  // ---- 記事を開く・閉じる ----
  const rel = r => { const a = app.getBoundingClientRect(); return { l: r.left - a.left, t: r.top - a.top, w: r.width, h: r.height, r: a.right - r.right, b: a.bottom - r.bottom }; };
  const FULL = 'inset(0px 0px 0px 0px)';
  function make(kind, id) {
    const el = document.createElement('section'); el.className = 'page'; el.dataset.kind = kind;
    el.innerHTML = kind === 'article' ? U.article(id, { isSaved: S.saved.includes(id) }) : kind === 'memo' ? U.memo() : kind === 'settings' ? U.settings(S.set, true) : kind === 'theme' ? U.theme(S.set) : kind === 'add' ? U.add({ added: S.added, url: S.url }) : U.onboarding(S.topics);
    if (kind === 'article' || kind === 'memo') { const m = $('main', el), pr = $('.prog', el); m.addEventListener('scroll', () => { const q = m.scrollHeight - m.clientHeight; const p = q > 0 ? m.scrollTop / q : 1; if (pr) pr.style.transform = `scaleX(${p})`; if (p > .97) el.dataset.end = 1; }, { passive: true }); }
    if (kind === 'add') $('#url', el).addEventListener('input', e => { S.url = e.target.value; keep(); });
    app.insertBefore(el, snackEl); return el;
  }
  const cardOf = id => { const v = $('#' + S.view); return $$(`.card[data-id="${id}"]`, v).sort((a, b) => !!a.closest('.rail') - !!b.closest('.rail'))[0]; };
  // 紙面の上を視線が動く。紙面全体(#views)と記事(page)を1枚の紙に載せ、同じカメラで動かす。
  // p=0 で紙面を見ている、p=1 で記事を読んでいる。指でなぞる途中の値もそのまま渡せる
  const clamp = x => Math.max(0, Math.min(1, x)), mix = (a, b, t) => a + (b - a) * t;
  function camera(el, card, id, lift = 0) {
    const sheet = $('#views'), view = card.closest('.view'), nav = $('#nav'), W = app.offsetWidth, H = app.offsetHeight, y = view.scrollTop;
    el.style.transform = '';
    const c = rel(card.getBoundingClientRect()), art = $('.art', card), f = art ? rel(art.getBoundingClientRect()) : c;
    // 行き先。絵のある記事は絵、今日のまとめは上の濃い面、見出しだけの記事は見出しに合わせる
    const goal = $('.hero', el) && (art || !card.matches('[style*="margin-top: 16px"]')) ? $('.hero', el) : id === 'memo' ? $('main>div', el) : $('main>.fade', el), g0 = rel(goal.getBoundingClientRect());
    const seen = g0.t > -g0.h * .5 && g0.t < H * .8, S1 = W / f.w, g = seen ? { x: W / 2, y: g0.t + g0.h / 2 } : { x: W / 2, y: H * .4 }, o = { x: f.l + f.w / 2, y: f.t + f.h / 2 };
    const X1 = g.x - S1 * o.x, Y1 = g.y - S1 * o.y, clip = { t: S1 * c.t + Y1, b: H - S1 * (c.t + c.h) - Y1, l: S1 * c.l + X1, r: W - S1 * (c.l + c.w) - X1 };
    // スクロール枠を外し、紙面を上から下まで1枚の紙にする
    const bar = $('.tabs', view); let pin = null;
    if (bar && y > 0) { pin = bar.cloneNode(true); Object.assign(pin.style, { position: 'absolute', left: 0, right: 0, top: rel(bar.getBoundingClientRect()).t + 'px', zIndex: 6 }); pin.setAttribute('aria-hidden', true); app.append(pin); }
    Object.assign(view.style, { height: view.scrollHeight + 'px', bottom: 'auto', top: -y + 'px', overflow: 'visible' }); sheet.style.transformOrigin = el.style.transformOrigin = '0 0'; sheet.style.willChange = el.style.willChange = 'transform';
    const words = art ? [...card.children].filter(n => n !== art && !n.contains(art) && !n.matches('.rib')) : [...card.children];
    const cam = {
      p: 0,
      set(p) {
        cam.p = p;
        // 視線が先に動き、あとから近づく。離れた記事へ移るときは、少しだけ顔を引く
        const pan = 1 - (1 - p) ** 1.7, S = Math.exp(Math.log(S1) * p ** 1.3) * (1 - lift * Math.sin(Math.PI * p)), X = mix(o.x, g.x, pan) - S * o.x, Y = mix(o.y, g.y, pan) - S * o.y, k = S / S1;
        sheet.style.transform = `translate(${X}px,${Y}px) scale(${S})`;
        el.style.transform = `translate(${X - k * X1}px,${Y - k * Y1}px) scale(${k})`;
        const q = 1 - clamp((p - .15) / .75); el.style.clipPath = `inset(${Math.max(0, clip.t * q)}px ${Math.max(0, clip.r * q)}px ${Math.max(0, clip.b * q)}px ${Math.max(0, clip.l * q)}px)`;
        el.style.opacity = clamp((p - .12) / .4); words.forEach(n => n.style.opacity = 1 - clamp(p / .4));
        nav.style.transform = `translateY(${p * 64}px)`; if (pin) pin.style.opacity = 1 - clamp(p / .3);
      },
      end() {
        Object.assign(view.style, { height: '', bottom: '', top: '', overflow: '' }); view.scrollTop = y; Object.assign(sheet.style, { transform: '', willChange: '', transformOrigin: '' }); Object.assign(el.style, { transform: '', clipPath: '', opacity: '', willChange: '', transformOrigin: '' });
        nav.style.transform = ''; pin?.remove(); words.forEach(n => n.style.opacity = '');
      },
      to: (z, t, ease) => new Promise(ok => {
        if (calm.matches) { cam.set(z); return ok(); }
        const p0 = cam.p; let t0; requestAnimationFrame(function step(now) { t0 ??= now; const u = clamp((now - t0) / t); cam.set(mix(p0, z, ease(u))); u < 1 ? requestAnimationFrame(step) : ok(); });
      }),
      far: Math.hypot(g.x - o.x, g.y - o.y) / H + Math.log(S1) * .35,
    };
    return cam;
  }
  const GAZE = u => { const s = u * (.45 + u * (1.65 - 1.1 * u)); return 1 - (1 - s) ** 1.6; }, EASE = u => 1 - (1 - u) ** 3;
  // 戻り先の記事が見えていなければ、見える位置まで紙面を送っておく
  function place(id) {
    const c = cardOf(id); if (!c) return null; const rail = c.closest('.rail'); if (rail) rail.scrollLeft = c.offsetLeft - 16;
    const r = rel(c.getBoundingClientRect()); if (r.t < 60 || r.b < 60) c.scrollIntoView({ block: 'center' }); return c;
  }
  const hush = () => snackEl.classList.remove('on');
  const openArticle = guard(async (id, card) => {
    hush();
    const kind = id === 'memo' ? 'memo' : 'article', el = make(kind, id); pages.push({ el, kind, id });
    if (card) { const cam = camera(el, card, id, .025); cam.set(0); await cam.to(1, 300 + Math.min(1, cam.far) * 100, GAZE); cam.end(); } else await done(anim(el, { transform: ['translateY(100%)', 'none'] }, 420));
    app.dataset.open = 1; $('[data-act=back]', el).focus({ preventScroll: true, focusVisible: false });
  });
  const close = guard(async held => {
    const p = pages.pop(); if (!p) return; const { el, id, kind } = p; hush();
    if ((kind !== 'article' && kind !== 'memo') || pages.length) { if (el.dataset.end && kind === 'article') setRead(id, true); const under = pages.at(-1)?.el || $('#views'); draw(S.view); anim(under, { transform: ['translateX(-24%)', 'none'] }, 200); await done(anim(el, { transform: [el.style.transform || 'none', 'translateX(100%)'] }, 190, 'cubic-bezier(.3,0,.1,1)', 0, 'both')); return el.remove(); }
    const wasRead = el.dataset.end, c = held ? null : place(id), cam = held || (c && camera(el, c, id));
    if (cam) { if (!held) cam.set(1); await cam.to(0, 130 + 150 * cam.p, held ? EASE : GAZE); cam.end(); }
    else { const t = el.style.transform || 'none'; await done(anim(el, { transform: [t, 'translateY(60px) scale(.94)'], opacity: [1, 0] }, 240, IN, 0, 'both')); }
    el.remove();
    if (wasRead) { await wait(60); setRead(id, true); if (S.view === 'saved') { draw('saved'); } else if (five().join() !== $$('.shelf .card').map(x => x.dataset.id).join()) setTimeout(() => S.view === 'home' && !pages.length && draw('home'), ms(560)); }
  });
  const push = guard(async (kind, id) => {
    hush();
    const under = pages.at(-1)?.el || $('#views'), el = make(kind, id); pages.push({ el, kind, id });
    anim(under, { transform: ['none', 'translateX(-24%)'] }, 230); await done(anim(el, { transform: ['translateX(100%)', 'none'] }, 230));
  });

  // ---- 紙をめくって次へ ----
  const order = () => S.view === 'saved' ? S.saved : [...(S.printed ? ['shared', 'logs'] : []), ...U.ALL];
  const nextOf = id => { const o = order(), i = o.indexOf(id), r = [...o.slice(i + 1), ...o.slice(0, Math.max(0, i))]; return r.find(x => x !== id && !S.read.includes(x)); };
  const turn = (el, sh, p) => { el.style.transformOrigin = '0 50%'; el.style.transform = `perspective(1500px) rotateY(${-p * 96}deg) translateX(${-p * 14}px)`; sh.style.opacity = p * .5; };
  function under(cur, id) { const el = make(id === 'memo' ? 'memo' : 'article', id); app.insertBefore(el, cur); const s = document.createElement('div'); Object.assign(s.style, { position: 'absolute', inset: 0, background: 'linear-gradient(90deg,rgba(0,0,0,.6),rgba(0,0,0,.12) 60%)', zIndex: 8, pointerEvents: 'none', opacity: 0 }); cur.append(s); return { el, s }; }
  async function finishTurn(top, n, id, p0) {
    const T0 = 300 * (1 - p0) + 60, ez = p0 ? OUT : 'cubic-bezier(.45,.05,.2,1)';
    anim(n.el, { transform: ['scale(.965)', 'none'] }, T0, OUT); anim(n.s, { opacity: [p0 * .5, .5] }, T0, 'linear', 0, 'both');
    await done(anim(top.el, { transform: [p0, 1].map(p => `perspective(1500px) rotateY(${-p * 96}deg) translateX(${-p * 14}px)`) }, T0, ez, 0, 'both'));
    top.el.remove(); pages[pages.length - 1] = { el: n.el, kind: id === 'memo' ? 'memo' : 'article', id }; setRead(top.id, true); if (S.view === 'saved') draw('saved');
  }
  const next = guard(async () => {
    const top = pages.at(-1), id = nextOf(top.id); if (!id) { top.el.dataset.end = 1; snack('ここまでで全部です'); setTimeout(() => close(), ms(500)); return; }
    top.el.style.transformOrigin = '0 50%'; await finishTurn(top, under(top.el, id), id, 0);
  });
  let pg = null;
  app.addEventListener('pointerdown', e => { const top = pages.at(-1); if (e.button || busy || !top || !(top.kind === 'article' || top.kind === 'memo') || !e.target.closest('.page>main')) return; pg = { x: e.clientX, y: e.clientY, top, pid: e.pointerId }; });
  app.addEventListener('pointermove', e => {
    if (!pg || e.pointerId !== pg.pid) return; const dx = e.clientX - pg.x, dy = e.clientY - pg.y, W = app.offsetWidth;
    if (!pg.dir) { if (Math.abs(dy) > 12 && Math.abs(dy) > Math.abs(dx)) { pg = null; return; } if (Math.abs(dx) < 14) return; dragged = true; pg.dir = dx < 0 ? 'next' : 'back'; try { pg.top.el.setPointerCapture(e.pointerId); } catch (_) {} if (pg.dir === 'next') { pg.id = nextOf(pg.top.id); if (pg.id) pg.n = under(pg.top.el, pg.id); } else if (pages.length < 2) { const c = place(pg.top.id); if (c) { pg.cam = camera(pg.top.el, c, pg.top.id); pg.cam.set(1); } } }
    pg.v = e.clientX - (pg.lx ?? e.clientX); pg.lx = e.clientX;
    if (pg.dir === 'next') { pg.p = Math.max(0, Math.min(1, -dx / W)); if (pg.n) turn(pg.top.el, pg.n.s, pg.p); else pg.top.el.style.transform = `translateX(${Math.max(-40, dx * .2)}px)`; }
    else if (pg.p = clamp((dx - 14) / W), pg.cam) pg.cam.set(1 - pg.p * .8);
    else { pg.top.el.style.transformOrigin = '50% 50%'; pg.top.el.style.transform = `translate(${pg.p * 60}px,${Math.max(-40, Math.min(40, dy * .15))}px) scale(${1 - pg.p * .16})`; }
  });
  const pgEnd = cancel => () => {
    const g = pg; pg = null; if (!g?.dir) return; setTimeout(() => dragged = false, 60); const el = g.top.el, ok = !cancel && (g.p > .3 || (g.dir === 'next' ? g.v < -7 : g.v > 7));
    if (ok && g.dir === 'back') return close(g.cam);
    if (g.cam) return guard(async () => { await g.cam.to(1, 240, EASE); g.cam.end(); })();
    if (ok && g.n) return guard(() => finishTurn(g.top, g.n, g.id, g.p))();
    const t = el.style.transform; el.style.transform = ''; if (g.n) g.n.s.style.opacity = 0; guard(() => done(anim(el, { transform: [t, g.dir === 'next' && g.n ? 'perspective(1500px) rotateY(0deg) translateX(0px)' : 'none'] }, 320, OUT)).then(() => { g.n?.el.remove(); g.n?.s.remove(); }))();
    if (g.dir === 'next' && !g.n && !cancel) snack('ここまでで全部です');
  };
  app.addEventListener('pointerup', pgEnd(false)); app.addEventListener('pointercancel', pgEnd(true));

  // ---- 押したとき ----
  const redraw = (kind, fn) => { const p = pages.at(-1), y = $('main', p.el).scrollTop; fn(); p.el.innerHTML = kind === 'theme' ? U.theme(S.set) : U.settings(S.set, true); };
  const CYCLE = { size: ['標準', '大きめ', '小さめ'], every: ['1時間ごと', '3時間ごと', '15分ごと'], notify: ['今日のまとめだけ', 'すべて', 'なし'] };
  const act = {
    open: (id, el) => openArticle(id, el), memo: (id, el) => openArticle('memo', el), pick: id => push('article', id), back: () => close(), push: id => push(id), view: id => go(id), next: () => next(),
    soon: () => snack('プロトタイプでは、まだ動きません'),
    talk: () => snack('Claudeアプリに、題名とURLを入れて開きます（見本）'),
    undo: () => { snackEl.classList.remove('on'); undo?.(); undo = null; },
    cat(id) {
      if (id === S.cat) return; const from = $('#home .bar').getBoundingClientRect(), y = home.scrollTop, dir = U.CATS.indexOf(id) > U.CATS.indexOf(S.cat) ? 1 : -1; S.cat = id; keep(); draw('home'); home.scrollTop = Math.min(y, 54); slideBar(from, $('#home .tabs'));
      settle($('.feed', home), dir * 16);
    },
    savedtab(id) { if (id === S.tab) return; const from = $('#saved .bar').getBoundingClientRect(); S.tab = id; keep(); draw('saved'); slideBar(from, $('#saved .tabs')); settle($('#saved .feed'), id === 'done' ? 16 : -16); },
    save(id, el) { const on = !S.saved.includes(id); setSaved(id, on); el.setAttribute('aria-pressed', on); $('svg', el).setAttribute('fill', on ? 'var(--co)' : 'none'); anim(el, { transform: on ? ['translateY(-14px)', 'translateY(3px)', 'none'] : ['scale(.8)', 'none'] }, 340, OUT); snack(on ? 'あとで読むに保存しました' : '保存をやめました'); },
    jump: guard(async id => { const top = pages.at(-1), n = under(top.el, id); top.el.style.transformOrigin = '0 50%'; await finishTurn(top, n, id, 0); }),
    async retry(id, el) { const st = $('.st', el.parentElement); el.disabled = true; el.textContent = '取得中'; st.textContent = '取得しています'; anim(el, { opacity: [1, .4, 1] }, 900, 'ease-in-out'); await wait(1000); S.srcs = S.srcs.map(s => s.id === id ? { ...s, err: false } : s); keep(); st.textContent = 'いま更新'; anim(st, { transform: ['translateY(10px)', 'none'], opacity: [0, 1] }, 300); await done(anim(el, { clipPath: [FULL, 'inset(0px 0px 0px 100%)'] }, 260, IN, 0, 'both')); el.remove(); },
    addsrc(id, el) {
      const on = !S.added.includes(id), s = U.RECO.find(x => x.id === id); S.added = S.added.filter(x => x !== id); S.srcs = S.srcs.filter(x => x.id !== id); if (on) { S.added.push(id); S.srcs = [{ ...s, now: true }, ...S.srcs]; } keep();
      el.setAttribute('aria-pressed', on); el.setAttribute('aria-label', `${s.n}を${on ? '外す' : '追加'}`); el.style.background = on ? 'var(--co)' : 'var(--band)'; el.style.color = on ? U.T : 'var(--ink)'; el.innerHTML = U.svg(on ? 'check' : 'plus', 22, 2.6); anim(el, { clipPath: ['inset(100% 0px 0px 0px)', FULL] }, 280); if (on) anim(el.firstChild, { transform: ['scale(.3) rotate(-45deg)', 'none'] }, 380, SPRING);
    },
    async addurl(_, el) {
      const page = el.closest('.page'), box = $('.found', page), raw = $('#url', page).value.trim(); let host = ''; try { host = new URL(/^https?:\/\//.test(raw) ? raw : 'https://' + raw).hostname; } catch (e) {}
      if (!host.includes('.')) { box.innerHTML = '<p style="margin:10px 0 0;font-size:14px;font-weight:700">URLを確かめてください。例：https://example.com</p>'; anim($('#url', page).parentElement, { transform: ['translateX(-8px)', 'translateX(7px)', 'translateX(-4px)', 'none'] }, 300, 'ease-out'); return; }
      box.innerHTML = `<div class="press run" style="height:84px;margin-top:12px"><div><span class="ln"><i></i><i></i><i></i></span><span>フィードを探しています</span></div></div>`; await wait(1200); if (!box.isConnected) return;
      const id = 'u-' + host; S.srcs = [{ id, n: host, k: host.replace(/^www\./, '').slice(0, 2).replace(/^./, c => c.toUpperCase()), c: 'vi', now: true }, ...S.srcs.filter(x => x.id !== id)]; S.url = ''; $('#url', page).value = ''; keep();
      box.innerHTML = `<div style="margin-top:12px;padding:14px;background:${U.v('gr')};color:${U.T};font-size:15px;font-weight:800;overflow-wrap:anywhere">${U.esc(host)} を追加しました<span style="display:block;font-size:13px;font-weight:400">見本の動作です。実際のフィードは読み込みません。</span></div>`; anim(box.firstChild, { clipPath: ['inset(0px 0px 100% 0px)', FULL] }, 360);
    },
    toggle(id, el) {
      const on = S.set[id] = !S.set[id]; keep(); el.setAttribute('aria-checked', on); $('.track', el).style.background = on ? 'var(--co)' : 'var(--hair)'; const k = $('.knob', el); k.style.transform = `translateX(${on ? 22 : 0}px)`; k.style.background = on ? U.T : 'var(--mut)';
      if (id === 'auto') { const r = el.getBoundingClientRect(); reveal(r.right - 30, r.top + r.height / 2, paint); }
    },
    cycle(id, el) { const o = CYCLE[id]; S.set[id] = o[(o.indexOf(S.set[id]) + 1) % o.length]; keep(); paint(); const t = $('.v', el); t.textContent = S.set[id]; anim(t, { transform: ['translateY(12px)', 'none'], opacity: [0, 1] }, 260); if (id === 'size') snack('記事の本文に反映します'); },
    theme(id, el, e) { const r = el.getBoundingClientRect(), x = e.clientX || r.left + 60, y = e.clientY || r.top + 60; reveal(x, y, () => { S.set.theme = id; if (isNight() && id !== 'dark') S.set.auto = false; keep(); paint(); redraw('theme', () => {}); const s = pages.at(-2); if (s?.kind === 'settings') s.el.innerHTML = U.settings(S.set, true); }); },
    topic(id, el) {
      const on = !S.topics.includes(id); S.topics = on ? [...S.topics, id] : S.topics.filter(x => x !== id); keep(); const t = U.TOPICS.find(x => x[0] === id), w = document.createElement('div'); w.innerHTML = U.topic(t, on); const n = w.firstChild; el.replaceWith(n); n.focus({ focusVisible: false });
      anim(n, on ? { clipPath: ['inset(0px 100% 0px 0px)', FULL] } : { transform: ['scale(.96)', 'none'] }, 320); if (on) anim($('.ck', n), { transform: ['scale(.2)', 'none'] }, 420, SPRING, 90); const l = $('.srclist'); l.textContent = U.srcOf(S.topics).join('、'); anim(l, { opacity: [.2, 1] }, 260, 'linear');
    },
    start: guard(async () => { // 選んだ色の面が落ちて、その下で紙面が組み上がる
      const p = pages.pop(), el = p.el; S.started = true; S.view = 'home'; keep(); draw('home'); drawNav(); $$('.view').forEach(v => v.classList.toggle('on', v.id === 'home'));
      $$('.in', el).forEach((n, i) => anim(n, { opacity: [1, 0], transform: ['none', 'translateY(-14px)'] }, 200, IN, i * 25, 'both')); const ts = $$('.topic', el);
      ts.forEach((n, i) => { const on = n.getAttribute('aria-pressed') === 'true'; anim(n, on ? { transform: ['none', `translateY(${560 + i * 30}px) rotate(${i % 2 ? 7 : -6}deg)`] } : { opacity: [1, 0] }, on ? 520 : 160, on ? 'cubic-bezier(.5,-.25,.8,.4)' : 'linear', on ? i * 40 : 0, 'both'); });
      await wait(430); const bg = anim(el, { opacity: [1, 0] }, 260, 'linear', 0, 'both'); compose(home, 60); await done(bg); el.remove();
      if (!S.hint) { S.hint = true; keep(); await wait(700); snack('記事は左右に動かせます。右で保存、左で既読'); const c = $('.card', home); if (c) anim(c, { transform: ['none', 'translateX(34px)', 'none', 'translateX(-22px)', 'none'] }, 1100, 'ease-in-out'); }
    }),
    reset() { pages.splice(0).forEach(p => p.el.remove()); const s = S.set; S = { ...fresh(), set: { ...U.DEF, theme: s.theme, auto: s.auto } }; keep(); paint(); boot(); },
  };
  app.addEventListener('click', e => {
    const el = e.target.closest('[data-act]'); if (!el) return; e.preventDefault(); if (dragged) return;
    const f = act[el.dataset.act]; if (f && (!busy || el.dataset.act === 'undo')) f(el.dataset.id, el, e);
  });
  addEventListener('keydown', e => {
    if (e.key === 'Escape' && pages.length && pages[0].kind !== 'onboarding') close();
    const t = pages.at(-1); if (t && (t.kind === 'article' || t.kind === 'memo') && !e.target.closest('input')) { if (e.key === 'ArrowRight') next(); if (e.key === 'ArrowLeft') close(); }
    if (e.key === 'Enter' && e.target.id === 'url') act.addurl('', e.target);
  });

  function boot() {
    drawNav(); $$('.view').forEach(v => v.classList.toggle('on', v.id === S.view)); draw(S.view);
    if (!S.started) { const el = make('onboarding'); pages.push({ el, kind: 'onboarding' }); $$('.in', el).forEach((n, i) => anim(n, { opacity: [0, 1], transform: ['translateY(20px)', 'none'] }, 520, OUT, 80 + i * 70)); $$('.topic', el).forEach((n, i) => anim(n, { clipPath: ['inset(0px 100% 0px 0px)', FULL] }, 420, OUT, 320 + i * 45)); } else compose($('#' + S.view), 60);
  }
  paint(); boot();
}

// Coranto の画面部品。文字列を返すだけの関数なので、デザイン案の書き出しにも同じものを使う。
(function (root) {
  const THEMES = {
    std:  { name: '標準', note: 'サーモンとラベンダーを使った、あたたかい配色です', bg: '#FFFBF8', ink: '#2B2126', tx: '#2B2126', mut: '#6F5F62', hair: '#EDDFD9', band: '#F9EEE9', co: '#F49C86', ye: '#F7D59A', bl: '#D3CDF2', gr: '#D8E2C6', vi: '#E8DBF6', ai: '#43324F' },
    vivid: { name: 'くっきり', note: '白地にはっきりした色。見出しが一番目に入ります', bg: '#FFFFFF', ink: '#15161A', tx: '#15161A', mut: '#5E6068', hair: '#E3E4E8', band: '#F1F2F5', co: '#FF7A59', ye: '#FFD24A', bl: '#BBD4FF', gr: '#BDEBCB', vi: '#DCD2FF', ai: '#15161A' },
    dark: { name: 'ダーク', note: '黒地に、少し落とした色。暗い場所向けです', bg: '#121317', ink: '#F2F2F4', tx: '#15161A', mut: '#A6A9B2', hair: '#2E3038', band: '#1D1E24', co: '#F98567', ye: '#EFC347', bl: '#9DBDF3', gr: '#A2D8B3', vi: '#C6B8F5', ai: '#33294F' },
  };
  const v = n => `var(--${n})`;
  const T = v('tx'); // 色つきの面に載せる文字と絵の線。ダークでも暗い色のまま

  const ARTICLES = [
    { id: 'kotlin', cat: 'Android', src: 'Kotlin Blog', t: '18分前', at: '12月24日 18:47', m: 4, art: 'build', c: 'co', more: 'ほか2件',
      title: 'Kotlin 2.3 が公開、Compose のビルドが速くなった', lead: '変更のない画面をまるごと読み飛ばすようになった。手元の計測と、設定で気をつける点をまとめる。',
      body: ['これまでは、1か所を直しただけでも関係のない画面まで組み立て直していた。新しい版では、入力が前回と同じなら処理そのものを省く。', '効果が大きいのは、画面の数が多く、共通の部品を細かく分けているプロジェクトだ。小さなアプリでは差が出にくい。'], quote: '速くなるのは、直していない部分だ。', h: '設定で気をつける点', end: '古いキャッシュが残っていると、効果を確かめにくい。最初の1回は消してから計測したい。' },
    { id: 'room', cat: 'Android', src: 'Zenn', t: '32分前', at: '12月24日 18:33', m: 12, art: 'db', c: 'ye',
      title: 'Room から SQLDelight に移して分かった、良い点と困った点', lead: 'SQLをそのまま書けるようになった代わりに、型の扱いを自分で決める場面が増えた。',
      body: ['移行は画面ごとに進めた。古い保存先を読み取り専用にして、新しい側へ少しずつ書き写していく。', '問い合わせの間違いがビルドの時点で見つかるのは、思った以上に心強い。'], quote: 'いちばん戸惑ったのは、型の扱いだった。', h: '困った点', end: '日付や列挙型の変換は、最初に方針を決めておかないと後で揃えるのが大変になる。' },
    { id: 'memo', cat: '', src: 'Claude', t: '7:00', at: '12月24日 7:00', memo: true, title: '戻る操作への対応と、CIの時短', lead: 'きのうの新着から、興味のメモに近い3件を選びました。',
      picks: [['back', '戻る処理を自前で書いた画面があるなら、先に読んでおきたい記事です。'], ['gha', 'CIの待ち時間を、どこから減らすかの順番が分かります。'], ['readme', 'エージェントに渡す約束ごとを、短く保つコツがまとまっています。']] },
    { id: 'wm', cat: 'Android', src: 'Qiita', t: '1時間前', at: '12月24日 18:05', m: 5, art: 'clock', c: 'bl',
      title: 'WorkManager が止まる原因を、ログから追いかけた', lead: '定期実行が、ある朝から動かなくなった。端末の省電力とアプリの書き方、両方に理由があった。',
      body: ['まず、いつ予約されて、いつ実行されたかを記録するところから始めた。', '並べてみると、画面を消した夜の間だけ間隔が大きく開いている。'], quote: '止まったのではなく、待たされていた。', h: '直したこと', end: '時刻ぴったりを前提にするのをやめ、次に開いたときに足りない分を取りに行く形へ変えた。' },
    { id: 'cf', cat: 'インフラ', src: 'はてなブックマーク', t: '2時間前', at: '12月24日 17:05', m: 3, art: 'worker', c: 'vi',
      title: 'Cloudflare Workers で RSS を配信する、いちばん小さい構成', lead: 'ファイル1つで、自分用のフィードを配れるところまでを順に作る。',
      body: ['必要なのは、記事の配列と、それをXMLに並べる短い関数だけだ。', '保存先は後から足せる。最初は配列を直接書いておけばよい。'], quote: '小さく配って、足りなくなったら足す。', h: '次に足すもの', end: '投稿の受け口を作るなら、合言葉の確認を先に入れておきたい。' },
    { id: 'gha', cat: 'インフラ', src: 'Zenn', t: '昨日', at: '12月23日 21:10', m: 5, art: 'queue', c: 'co',
      title: 'GitHub Actions の待ち時間を半分にした手順', lead: '順番に流していた作業を並べ直し、使い回せるものは残すようにした。',
      body: ['最初に、どこで待っているかを一覧にした。長いのは準備の部分だった。', '準備の結果を保存し、テストは2つに分けて同時に走らせた。'], quote: '速くする前に、待っている場所を数える。', h: '効かなかったこと', end: '細かく分けすぎると、準備のほうが長くなってしまう。' },
    { id: 'hono', cat: 'Web', src: 'Qiita', t: '昨日', at: '12月23日 19:40', m: 4, art: 'api', c: 'vi',
      title: 'Hono で作る、いちばん小さな投稿API', lead: '受け取って、確かめて、返す。3つの処理だけのAPIを書いてみる。',
      body: ['受け取る形を先に決めておくと、確かめる処理は短くなる。', '返す内容は、成功と失敗で形をそろえておくと呼び出す側が楽になる。'], quote: '受け取る形を決めれば、半分は終わっている。', h: '公開する前に', end: '誰でも投稿できる状態のまま置かないこと。鍵の確認を最初に入れる。' },
    { id: 'back', cat: 'Android', src: 'Android Developers Blog', s: 'Android Dev. Blog', t: '昨日', at: '12月23日 10:00', m: 3, art: 'back', c: 'gr',
      title: 'Android 16 の「予測型の戻る操作」に対応するときのメモ', lead: '戻る途中で、行き先が少し見える。その間の見せ方をアプリ側で決められる。',
      body: ['指の動きに合わせて画面を縮め、離したら元の場所へ収める。', '途中でやめたときに、きれいに戻ることも同じくらい大事だ。'], quote: '戻る先が見えると、迷わない。', h: '確かめること', end: '自前で戻る処理を書いている画面は、先に洗い出しておきたい。' },
    { id: 'webview', cat: 'Android', src: 'はてなブックマーク', t: '昨日', at: '12月23日 08:20', m: 8, art: 'device', c: 'bl',
      title: 'WebView の表示が崩れる端末を、手元で再現するまで', lead: '再現できない不具合を、端末の設定をひとつずつ揃えて追い込んだ記録。',
      body: ['報告をくれた人の端末と同じ文字サイズ、同じ表示倍率にそろえた。', '最後に残った違いは、画面を分割して使っていたことだった。'], quote: '再現しないのは、まだ揃っていないだけ。', h: '学んだこと', end: '報告の画面に、文字サイズと表示倍率を自動で添えるようにした。' },
    { id: 'readme', cat: 'AI', src: 'Zenn', t: '昨日', at: '12月23日 07:30', m: 4, art: 'chat', c: 'gr',
      title: 'エージェントに読ませる README の書き方', lead: '人向けの説明と、エージェント向けの約束ごとは分けて書くと伝わりやすい。',
      body: ['最初に置くのは、動かし方と、触ってはいけない場所だ。', '長い背景の説明は別の文書に移し、必要なときだけ読ませる。'], quote: '約束ごとは、短いほど守られる。', h: '見直しの目安', end: '同じ注意を2回したら、書き足す合図だと考えている。' },
    { id: 'rss', cat: 'Web', src: 'Zenn', t: '3日前', at: '12月21日 12:00', m: 3, art: 'worker', c: 'vi',
      title: 'RSS と Atom の違いを、実物を並べて確かめる', lead: '名前は似ていても、日付や本文の入れ方が違う。同じ記事を両方で書いて比べる。',
      body: ['まず日付の書き方が違う。読み取る側は両方に備える必要がある。', '本文を入れる場所も、要約と全文で分かれている。'], quote: '迷ったら、読む側に優しいほうを選ぶ。', h: '自分で配るなら', end: '新しく作るなら、決まりがはっきりしているAtomが扱いやすい。' },
    { id: 'wal', cat: 'インフラ', src: 'Qiita', t: '4日前', at: '12月20日 20:15', m: 5, art: 'db', c: 'ye',
      title: 'SQLite の WAL を図で理解する', lead: '書き込みを別の紙に控えておき、あとでまとめて清書する。そう考えると分かりやすい。',
      body: ['控えに書いている間も、元の紙は読める。だから読み書きがぶつかりにくい。', '控えが長くなったら、元の紙へ書き写して空にする。'], quote: '控えを取るから、待たせない。', h: '気をつける点', end: '保存先をコピーするときは、控えのファイルも一緒に扱うこと。' },
    { id: 'perf', cat: 'Web', src: 'web.dev', t: '5日前', at: '12月19日 09:00', m: 4, art: 'clock', c: 'bl',
      title: '表示速度の測り方を見直す', lead: '数字を1つに絞らず、待たされたと感じる場面ごとに測る。',
      body: ['最初に何かが見えるまでと、触れるようになるまでは別の時間だ。', '手元の速い端末だけで測ると、遅さに気づけない。'], quote: '遅さは、場面ごとに違う。', h: '始め方', end: 'まずは一番よく開かれる画面を1つ選び、同じ条件で繰り返し測る。' },
    { id: 'gradle', cat: 'Android', src: 'Zenn', t: '先週', at: '12月17日 22:05', m: 5, art: 'build', c: 'gr',
      title: 'Gradle のキャッシュを CI で効かせる', lead: '手元では速いのに、CIでは毎回最初から。原因は保存する場所にあった。',
      body: ['保存する範囲を広げすぎると、読み込むだけで時間がかかる。', '変わりにくいものと変わりやすいものを分けて保存した。'], quote: '残すものは、少ないほど速い。', h: '確かめ方', end: '同じ変更で2回続けて流し、2回目がどれだけ省けたかを見る。' },
    { id: 'play', cat: 'Android', src: 'はてなブックマーク', t: '3日前', at: '12月21日 18:30', m: 15, art: 'back', c: 'gr',
      title: '個人開発のアプリを Google Play で公開するまでの手順', lead: '作り終えてからが意外と長い。準備するものと順番を並べた。',
      body: ['説明文と画像、プライバシーポリシーは早めに用意しておく。', 'テストに参加してくれる人を集めるところで、一番時間がかかった。'], quote: '作り終えてからが、もう一仕事。', h: '先にやっておくこと', end: 'テストの参加者は、開発の途中から声をかけておくと楽になる。' },
    { id: 'shared', cat: 'Android', src: 'Android Developers Blog', s: 'Android Dev. Blog', t: 'いま', at: '12月24日 19:05', m: 4, art: 'device', c: 'ye', fresh: true,
      title: '画面の切り替えを、1枚の絵でつなぐ', lead: '一覧の絵がそのまま次の画面の絵になる。どこから来たかが分かる動きの作り方。',
      body: ['前の画面と次の画面で、同じ絵に同じ名前をつけておく。', '文字は絵より少し遅れて出すと、目が追いやすい。'], quote: '動きは、行き先の説明になる。', h: 'やりすぎない', end: 'つなぐものは1つに絞る。全部が動くと、どれを見ればよいか分からなくなる。' },
    { id: 'logs', cat: 'AI', src: 'Zenn', t: 'いま', at: '12月24日 19:04', m: 3, art: 'chat', c: 'vi', fresh: true,
      title: 'AIに渡すログを、短くしてから渡す', lead: '全部貼るより、前後の数行と変更点だけのほうが答えが安定した。',
      body: ['同じ行の繰り返しは、回数だけ残して省く。', '何を期待していたかを一行添えると、話が早い。'], quote: '減らすことも、伝え方のうち。', h: '残すもの', end: '最初のエラーと、その直前に変えた内容は必ず残す。' },
  ];
  const byId = Object.fromEntries(ARTICLES.map(a => [a.id, a]));
  const SOURCES = [
    { id: 'zenn', n: 'Zenn トレンド', k: 'Zn', c: 'bl' }, { id: 'qiita', n: 'Qiita 人気の記事', k: 'Qi', c: 'gr' }, { id: 'hatena', n: 'はてなブックマーク テクノロジー', k: 'Hb', c: 'ye' },
    { id: 'adb', n: 'Android Developers Blog', k: 'Ad', c: 'gr' }, { id: 'kt', n: 'Kotlin Blog', k: 'Kt', c: 'co' }, { id: 'pk', n: 'Publickey', k: 'Pk', c: 'vi', err: true },
  ];
  const RECO = [{ id: 'zenn-a', n: 'Zenn トピック「Android」', k: 'Zn', c: 'bl' }, { id: 'qiita-k', n: 'Qiita タグ「Kotlin」', k: 'Qi', c: 'gr' }, { id: 'gh', n: 'GitHub ブログ', k: 'Gh', c: 'ye' }, { id: 'cfb', n: 'Cloudflare ブログ', k: 'Cf', c: 'co' }];
  const TOPICS = [['Android', 'gr', ['Android Developers Blog', 'Kotlin Blog']], ['Web', 'bl', ['web.dev']], ['AI', 'vi', ['Anthropic ニュース']], ['インフラ', 'ye', ['Publickey']], ['iOS', 'co', ['Swift.org ブログ']], ['セキュリティ', 'bl', ['JPCERT/CC']], ['データ', 'gr', ['BigQuery リリースノート']], ['ゲーム開発', 'vi', ['Unity ブログ']]];
  const CATS = ['トップ', '新着', 'Android', 'Web', 'AI', 'インフラ'];

  // ---- 小さな部品 ----
  const esc = s => String(s).replace(/[&<>"']/g, c => `&#${c.charCodeAt(0)};`);
  const a = (act, id, style, inner, cls = '') => `<a href="#" data-act="${act}"${id ? ` data-id="${id}"` : ''}${cls ? ` class="${cls}"` : ''} style="display: block; color: inherit; text-decoration: none; ${style}">${inner}</a>`;
  const h = (tag, size, txt, m = '0', lh = 1.42) => `<${tag} style="margin: ${m}; font-size: ${size}px; line-height: ${lh}; font-weight: 800">${txt}</${tag}>`;
  const meta = (s, t, c = v('mut')) => `<span style="display: block; font-size: 12px; line-height: 18px; color: ${c}"><b>${s}</b>　${t}</span>`;
  const ICON = { search: 'M20 20l-4-4M18 11a7 7 0 1 1-14 0 7 7 0 0 1 14 0z', set: 'M4 8h9.5M18.5 8H20M4 16h1.5M10.500 16H20M18.500 8a2.500 2.500 0 1 1-5 0 2.500 2.500 0 0 1 5 0zM10.500 16a2.500 2.500 0 1 1-5 0 2.500 2.500 0 0 1 5 0z', back: 'M15 5l-7 7 7 7', save: 'M6 4h12v17l-6-4-6 4z', share: 'M12 15V4M8 8l4-4 4 4M5 13v7h14v-7', plus: 'M12 5v14M5 12h14', check: 'M5 12l5 5 9-10', next: 'M9 5l7 7-7 7' };
  const svg = (p, w = 22, sw = 2, fill = 'none') => `<svg width="${w}" height="${w}" viewBox="0 0 24 24" fill="${fill}" stroke="currentColor" stroke-width="${sw}" stroke-linecap="round" stroke-linejoin="round" aria-hidden="true" style="display: block"><path d="${ICON[p]}"></path></svg>`;
  const ib = (label, icon, act, id = '', extra = '') => `<button aria-label="${label}" data-act="${act}"${id ? ` data-id="${id}"` : ''} style="width: 48px; height: 48px; flex: none; border: 0; padding: 0; background: transparent; color: inherit; display: flex; align-items: center; justify-content: center; ${extra}">${svg(icon)}</button>`;
  const btn = (label, act, main, id = '', s = '') => `<button data-act="${act}"${id ? ` data-id="${id}"` : ''} style="height: 52px; border: 0; padding: 0 16px; font-size: 15px; font-weight: 800; ${main ? `background: ${v('ink')}; color: ${v('bg')}` : `background: transparent; color: ${v('ink')}; box-shadow: inset 0 0 0 1.5px ${v('ink')}`}; ${s}">${label}</button>`;

  function art(k, c, w, hh, style = '') {
    const W = '#FFFFFF', S = `stroke="${T}"`, wide = w / hh > 1.6, H = 200 / (w / hh);
    const d = {
      build: `<g fill="${T}"><rect x="20" y="52" width="150" height="20"></rect><rect x="20" y="80" width="104" height="20"></rect><rect x="20" y="108" width="62" height="20"></rect></g><rect x="20" y="136" width="28" height="20" fill="${W}"></rect><path d="M182 62v84M182 146l-12-13M182 146l12-13" fill="none" stroke="${W}" stroke-width="7"></path>`,
      db: `<g ${S} stroke-width="5"><path d="M22 72v58c0 9 12 15 27 15s27-6 27-15V72" fill="${W}"></path><ellipse cx="49" cy="72" rx="27" ry="14" fill="${W}"></ellipse><path d="M124 72v58c0 9 12 15 27 15s27-6 27-15V72" fill="${v('co')}"></path><ellipse cx="151" cy="72" rx="27" ry="14" fill="${v('co')}"></ellipse><path d="M84 106h28M112 106l-9-9M112 106l-9 9" fill="none"></path></g>`,
      clock: `<circle cx="100" cy="100" r="44" fill="${W}"></circle><path d="M100 56a44 44 0 1 1-42 31" fill="none" ${S} stroke-width="8"></path><path d="M100 74v28l18 12" fill="none" ${S} stroke-width="7"></path><circle cx="72" cy="64" r="8" fill="${v('co')}"></circle>`,
      worker: `<rect x="78" y="78" width="44" height="44" fill="${T}"></rect><rect x="91" y="91" width="18" height="18" fill="${v('ye')}"></rect><g fill="none" ${S} stroke-width="6"><path d="M136 78a32 32 0 0 1 0 44M152 64a54 54 0 0 1 0 72M64 78a32 32 0 0 0 0 44M48 64a54 54 0 0 0 0 72"></path></g>`,
      back: `<rect x="68" y="54" width="54" height="84" rx="9" fill="${W}" ${S} stroke-width="6"></rect><rect x="92" y="64" width="54" height="84" rx="9" fill="${T}"></rect><path d="M138 106H48M48 106l15-15M48 106l15 15" fill="none" stroke="${v('co')}" stroke-width="8"></path>`,
      queue: `<g fill="${T}"><rect x="24" y="62" width="44" height="30"></rect><rect x="76" y="62" width="44" height="30"></rect><rect x="24" y="108" width="70" height="30"></rect></g><rect x="128" y="62" width="44" height="30" fill="${W}"></rect><rect x="102" y="108" width="70" height="30" fill="${W}"></rect>`,
      api: `<g fill="none" ${S} stroke-width="8"><path d="M66 58c-18 0-14 18-14 28s-4 14-12 14c8 0 12 4 12 14s-4 28 14 28M134 58c18 0 14 18 14 28s4 14 12 14c-8 0-12 4-12 14s4 28-14 28"></path></g><circle cx="80" cy="100" r="8" fill="${T}"></circle><circle cx="100" cy="100" r="8" fill="${v('co')}"></circle><circle cx="120" cy="100" r="8" fill="${T}"></circle>`,
      device: `<rect x="64" y="52" width="72" height="96" rx="9" fill="${W}" ${S} stroke-width="6"></rect><rect x="76" y="66" width="48" height="26" fill="${v('co')}"></rect><rect x="76" y="100" width="22" height="30" fill="${T}"></rect><rect x="118" y="106" width="34" height="30" fill="${T}" transform="rotate(9 118 106)"></rect>`,
      chat: `<path d="M36 58h90v50H70l-16 16v-16H36z" fill="${W}" ${S} stroke-width="6" stroke-linejoin="round"></path><path d="M50 76h60M50 91h38" ${S} stroke-width="6"></path><path d="M96 118h70v28h-12v14l-14-14H96z" fill="${T}"></path>`,
    }[k];
    const vb = wide ? `${100 - 62 * w / hh} 38 ${124 * w / hh} 124` : '0 0 200 200';
    return `<svg class="art" width="${w}" height="${hh}" viewBox="${vb}" preserveAspectRatio="xMidYMid slice" aria-hidden="true" style="display: block; width: 100%; height: ${hh}px; background: ${v(c)}; ${style}">${d}</svg>`;
  }

  // ---- 記事の見せ方 ----
  const open = (x, style, inner) => a(x.memo ? 'memo' : 'open', x.id, 'position: relative; ' + style, inner, 'card');
  const hero = x => open(x, '', `${art(x.art, x.c, 358, 158)}${h('h2', 24, x.title, '10px 0 6px', 1.35)}<p style="margin: 0 0 4px; font-size: 14px; line-height: 1.65">${x.lead}</p>${meta(x.src, x.t + (x.more ? '　' + x.more : ''))}`);
  const memoTile = (x, s = '') => open(x, `padding: 11px 12px; background: ${v('ai')}; color: #FFFFFF; ${s}`, `<span style="display: block; font-size: 12px; line-height: 18px; color: ${v('vi')}; font-weight: 700">今日のまとめ</span>${h('h3', 15, byId.memo.title, '2px 0 0')}`);
  const small = (x, s = '', tm) => x.memo ? memoTile(x, s) : open(x, `padding: 11px 12px; background: ${v(x.c)}; color: ${T}; ${s}`, h('h3', 15, x.title, '0 0 6px') + meta(x.src, tm || x.t, T));
  const tall = (x, tm) => x.memo ? memoTile(x) : open(x, `background: ${v(x.c)}; color: ${T}`, `${art(x.art, x.c, 174, 104)}<span style="display: block; padding: 0 12px 12px">${h('h3', 16, x.title, '0 0 6px')}${meta(x.s || x.src, tm || x.t, T)}</span>`);
  const row = (x, tm) => x.memo ? memoTile(x, 'margin-top: 14px') : open(x, 'display: flex; gap: 12px; align-items: center; margin-top: 14px', `<span style="flex: none; width: 112px">${art(x.art, x.c, 112, 76)}</span><span style="flex: 1; min-width: 0">${h('h3', 15, x.title, '0 0 4px')}${meta(x.src, tm || x.t)}</span>`);
  const head = x => x.memo ? row(x) : open(x, 'margin-top: 16px', `${h('h2', 21, x.title, '0 0 6px', 1.4)}<span style="display: block; margin-bottom: 4px; font-size: 14px; line-height: 1.65">${x.lead}</span>${meta(x.src, x.t)}`);
  const pair = (l, r) => `<div style="display: grid; grid-template-columns: minmax(0, 1fr) minmax(0, 1fr); gap: 10px; margin-top: 14px">${l}${r}</div>`;
  const stack = (x, y) => `<div style="display: flex; flex-direction: column; gap: 10px">${small(x)}${y ? small(y, 'flex: 1') : ''}</div>`;
  // 紙面を1枚組む。kで組み方を交互に変える
  function front(list, k = 0) {
    const q = [...list]; let o = '';
    if (k % 2 === 0) {
      const i = q.findIndex(x => !x.memo); if (i >= 0) o += hero(q.splice(i, 1)[0]);
      const g = q.splice(0, 3);
      if (g.length === 3) o += pair(tall(g[0]), stack(g[1], g[2])); else if (g.length === 2) o += pair(tall(g[0]), tall(g[1])); else if (g.length) o += row(g[0]);
      if (q.length) o += row(q.shift());
    } else {
      const g = q.splice(0, 3);
      if (g.length === 3) o += pair(stack(g[0], g[1]), tall(g[2])); else if (g.length === 2) o += pair(tall(g[0]), tall(g[1])); else if (g.length) o += row(g[0]);
      if (q.length) o += head(q.shift());
    }
    return o + (q.length ? front(q, k + 1) : '');
  }
  const pick = ids => ids.map(i => byId[i]);
  const PAGE1 = ['kotlin', 'room', 'memo', 'wm', 'cf'], PAGE2 = ['gha', 'hono', 'back', 'webview'], ALL = [...PAGE1.filter(i => i !== 'memo'), ...PAGE2, 'readme'];

  // ---- 画面 ----
  const bar = `<i class="bar" style="position: absolute; left: 0; right: 0; bottom: 0; height: 4px; background: ${v('co')}"></i>`;
  const tabs = cur => `<nav class="tabs" aria-label="分野" style="display: flex; justify-content: space-between; padding: 0 16px; font-size: 14px; background: ${v('bg')}; border-bottom: 1px solid ${v('hair')}">${CATS.map(c => `<a href="#" data-act="cat" data-id="${c}"${c === cur ? ' aria-current="page"' : ''} style="position: relative; height: 44px; display: flex; align-items: center; text-decoration: none; ${c === cur ? `color: ${v('ink')}; font-weight: 800` : `color: ${v('mut')}`}">${c}${c === cur ? bar : ''}</a>`).join('')}</nav>`;
  const nav = cur => `<nav class="nav" aria-label="メイン" style="flex: none; height: 58px; display: grid; grid-template-columns: repeat(3, minmax(0, 1fr)); padding: 0 16px; font-size: 13px; border-top: 1px solid ${v('hair')}; background: ${v('bg')}">${[['home', 'ホーム'], ['saved', 'あとで読む'], ['sources', 'ソース']].map(([i, n]) => `<a href="#" data-act="view" data-id="${i}"${i === cur ? ' aria-current="page"' : ''} style="position: relative; display: flex; align-items: center; justify-content: center; text-decoration: none; ${i === cur ? `color: ${v('ink')}; font-weight: 800` : `color: ${v('mut')}`}">${n}${i === cur ? `<i class="bar" style="position: absolute; top: -1px; left: 30%; right: 30%; height: 3px; background: ${v('co')}"></i>` : ''}</a>`).join('')}</nav>`;
  const title = (t, right, size = 30) => `<div style="display: flex; align-items: center; padding: 6px 4px 0 16px"><h1 style="flex: 1; margin: 0; font-size: ${size}px; line-height: 48px; font-weight: 800; letter-spacing: ${size === 30 ? '-0.05em' : '-0.02em'}">${t}</h1>${right}</div>`;
  const sub = (t, right = '') => `<header style="flex: none; display: flex; align-items: center; padding: 4px; border-bottom: 1px solid ${v('hair')}; position: relative">${ib('戻る', 'back', 'back')}<h1 style="flex: 1; margin: 0; font-size: 17px; line-height: 24px; font-weight: 800">${t}</h1>${right}</header>`;

  const shelf = ids => ids.length ? `<section class="shelf" style="margin: 24px 0; padding: 18px 0 20px; background: ${v('band')}"><div style="display: flex; align-items: center; justify-content: space-between; padding: 0 16px; margin-bottom: 6px">${h('h2', 18, '保存した中から、5分で読める')}<a href="#" data-act="view" data-id="saved" style="font-size: 13px; color: ${v('ink')}; padding: 12px 0">すべて</a></div><div class="rail" style="display: flex; gap: 12px; overflow: hidden; padding: 0 16px">${pick(ids).map(x => a('open', x.id, 'position: relative; flex: none; width: 148px', art(x.art, x.c, 148, 96) + h('h3', 14, x.title, '8px 0 4px', 1.45) + meta(x.src, `約${x.m}分`), 'card')).join('')}</div></section>` : '<div style="height: 24px"></div>';
  function feed(cat, shelfIds, digest) {
    if (cat === 'トップ') return `<div style="padding: 0 16px">${front(pick(digest ? PAGE1 : PAGE1.filter(i => i !== 'memo')), 0)}</div>${shelf(shelfIds)}<div style="padding: 0 16px">${front(pick(PAGE2), 1)}</div>`;
    if (cat === '新着') return `<div style="padding: 0 16px">${pick(ALL).map(x => open(x, `padding: 14px 0; border-bottom: 1px solid ${v('hair')}`, h('h3', 17, x.title, '0 0 4px') + meta(x.src, x.t))).join('')}</div>`;
    return `<div style="padding: 0 16px">${front(ARTICLES.filter(x => x.cat === cat && !x.fresh), 0)}</div>`;
  }
  const home = ({ cat = 'トップ', shelfIds = ['rss', 'wal', 'perf'], digest = true } = {}) => `${title('Coranto', ib('検索', 'search', 'soon') + ib('設定', 'set', 'push', 'settings'))}${tabs(cat)}<div class="press"></div><main class="feed" style="padding: 14px 0 28px">${feed(cat, shelfIds, digest)}</main>`;

  function saved({ tab = 'todo', ids = ['rss', 'wal', 'gradle', 'room', 'play'], done = [] } = {}) {
    const tb = (i, n) => `<button role="tab" data-act="savedtab" data-id="${i}" aria-selected="${tab === i}" style="position: relative; height: 44px; border: 0; padding: 0; background: transparent; font-size: 15px; ${tab === i ? `color: ${v('ink')}; font-weight: 800` : `color: ${v('mut')}`}">${n}${tab === i ? bar : ''}</button>`;
    const list = pick(tab === 'todo' ? ids : done), q = list.filter(x => x.memo || x.m <= 5), l = list.filter(x => !x.memo && x.m > 5), mt = x => `約${x.m}分`;
    let o = '';
    if (!list.length) o = `<div style="padding: 72px 24px; text-align: center">${h('p', 18, tab === 'todo' ? 'とっておいた記事はありません' : 'まだ読み終えた記事はありません', '0 0 8px')}<p style="margin: 0; font-size: 14px; line-height: 1.7; color: ${v('mut')}">${tab === 'todo' ? 'ホームの記事を右へ動かすと、ここに入ります。' : '最後まで読んだ記事が、ここに並びます。'}</p></div>`;
    else if (tab === 'done') o = `<div style="padding: 0 16px 24px">${list.map(x => row(x, '読みました')).join('')}</div>`;
    else {
      if (q.length) {
        let g = '', r = [...q];
        const i = r.findIndex(x => !x.memo); if (i > 0) r.unshift(r.splice(i, 1)[0]);
        while (r.length) { const n = r.splice(0, 3); g += n.length === 3 ? pair(tall(n[0], mt(n[0])), `<div style="display: flex; flex-direction: column; gap: 10px">${small(n[1], '', mt(n[1]))}${small(n[2], 'flex: 1', mt(n[2]))}</div>`) : n.length === 2 ? pair(tall(n[0], mt(n[0])), tall(n[1], mt(n[1]))) : row(n[0], n[0].memo ? '' : mt(n[0])); }
        o += `<section style="padding: 18px 16px 24px">${h('h2', 20, '5分で読める')}${g}</section>`;
      }
      if (l.length) o += `<section style="padding: 0 16px 24px"><div style="border-top: 3px solid ${v('ink')}; padding-top: 12px">${h('h2', 20, 'じっくり読む', '0 0 12px')}</div>${open(l[0], '', art(l[0].art, l[0].c, 358, 150) + h('h3', 21, l[0].title, '10px 0 6px', 1.38) + meta(l[0].src, mt(l[0])))}${l.slice(1).map(x => row(x, mt(x))).join('')}</section>`;
      o += `<p style="margin: 0; padding: 14px 16px; background: ${v('band')}; font-size: 13px; line-height: 20px; color: ${v('mut')}">読み終わった記事は「読んだ」に移ります。</p>`;
    }
    return `${title('あとで読む', ib('検索', 'search', 'soon'), 28)}<div role="tablist" aria-label="表示" class="tabs" style="display: flex; gap: 24px; padding: 0 16px; background: ${v('bg')}; border-bottom: 1px solid ${v('hair')}">${tb('todo', 'これから')}${tb('done', '読んだ')}</div><main class="feed">${o}</main>`;
  }

  const mark = (k, c) => `<span aria-hidden="true" style="flex: none; width: 44px; height: 44px; background: ${v(c)}; color: ${T}; font-size: 15px; font-weight: 800; display: flex; align-items: center; justify-content: center">${k}</span>`;
  const srcRow = s => `<div class="src" data-id="${s.id}" style="display: flex; align-items: center; gap: 14px; min-height: 68px; border-bottom: 1px solid ${v('hair')}">${mark(s.k, s.c)}<div style="flex: 1; min-width: 0"><div style="font-size: 15px; line-height: 22px; font-weight: 700; overflow: hidden; text-overflow: ellipsis; white-space: nowrap">${esc(s.n)}</div><div class="st" style="font-size: 12px; line-height: 18px; color: ${v('mut')}">${s.err ? '取得できませんでした' : s.now ? 'いま追加しました' : '8分前に更新'}</div></div>${s.err ? `<button data-act="retry" data-id="${s.id}" style="flex: none; height: 44px; padding: 0 14px; border: 0; background: ${v('co')}; color: ${T}; font-size: 13px; font-weight: 800">再試行</button>` : ''}</div>`;
  const sources = ({ list = SOURCES } = {}) => `${title('ソース', ib('ソースを追加', 'plus', 'push', 'add'), 28)}<main class="feed" style="padding: 8px 16px 28px"><div style="border-top: 3px solid ${v('ink')}; padding-top: 12px">${h('h2', 18, 'フィード', '0 0 4px')}</div><div class="srcs">${list.map(srcRow).join('')}</div></main>`;

  const add = ({ added = [], url = '' } = {}) => `${sub('ソースを追加')}<main style="padding: 20px 16px 28px"><label for="url" style="display: block; font-size: 21px; line-height: 1.4; font-weight: 800; margin-bottom: 12px">サイトのURLを貼ると、フィードを探します</label><div style="display: flex"><input id="url" type="url" inputmode="url" autocomplete="off" placeholder="https://" value="${esc(url)}" style="flex: 1; min-width: 0; height: 52px; box-sizing: border-box; padding: 0 14px; border: 2px solid ${v('ink')}; border-radius: 0; background: ${v('bg')}; color: ${v('ink')}; font: inherit; font-size: 16px"><button data-act="addurl" style="flex: none; height: 52px; padding: 0 20px; border: 0; background: ${v('ink')}; color: ${v('bg')}; font-size: 15px; font-weight: 800">探す</button></div><div class="found" aria-live="polite"></div><div style="border-top: 3px solid ${v('ink')}; margin-top: 28px; padding-top: 12px">${h('h2', 18, 'おすすめ', '0 0 4px')}</div>${RECO.map(s => { const on = added.includes(s.id); return `<div style="display: flex; align-items: center; gap: 14px; min-height: 64px; border-bottom: 1px solid ${v('hair')}">${mark(s.k, s.c)}<span style="flex: 1; font-size: 15px; font-weight: 700">${s.n}</span><button class="plus" data-act="addsrc" data-id="${s.id}" aria-label="${s.n}を${on ? '外す' : '追加'}" aria-pressed="${on}" style="flex: none; width: 48px; height: 48px; border: 0; padding: 0; background: ${on ? v('co') : v('band')}; color: ${on ? T : v('ink')}; display: flex; align-items: center; justify-content: center">${svg(on ? 'check' : 'plus', 22, 2.6)}</button></div>`; }).join('')}<div style="margin-top: 24px">${[['OPMLを読み込む', 'ほかのリーダーからまとめて移せます', 'ye']].map(([n, d, c]) => a('soon', '', `padding: 14px; background: ${v(c)}; color: ${T}`, h('h3', 16, n, '0 0 6px') + `<span style="display: block; font-size: 13px; line-height: 1.6">${d}</span>`)).join('')}</div></main>`;

  const sw = (id, label, on) => `<button role="switch" aria-checked="${on}" data-act="toggle" data-id="${id}" style="width: 100%; min-height: 56px; border: 0; padding: 0; background: transparent; color: inherit; display: flex; align-items: center; gap: 12px; text-align: left; font-size: 15px; border-bottom: 1px solid ${v('hair')}"><span style="flex: 1">${label}</span><span class="track" style="flex: none; position: relative; width: 50px; height: 28px; background: ${on ? v('co') : v('hair')}"><span class="knob" style="position: absolute; top: 4px; left: 4px; width: 20px; height: 20px; background: ${on ? T : v('mut')}; transform: translateX(${on ? 22 : 0}px)"></span></span></button>`;
  const val = (act, id, label, x) => `<button data-act="${act}" data-id="${id}" style="width: 100%; min-height: 56px; border: 0; padding: 0; background: transparent; color: inherit; display: flex; align-items: center; gap: 10px; text-align: left; font-size: 15px; border-bottom: 1px solid ${v('hair')}"><span style="flex: 1">${label}</span>${x ? `<span class="v" style="flex: none; font-size: 14px; font-weight: 700">${x}</span>` : ''}<span style="flex: none; color: ${v('mut')}">${svg('next', 18)}</span></button>`;
  const DEF = { theme: 'std', size: '標準', every: '1時間ごと', wifi: false, notify: '今日のまとめだけ', auto: true, digest: true };
  const group = (t, x) => `<section style="padding: 0 16px 26px"><div style="border-top: 3px solid ${v('ink')}; padding-top: 12px">${h('h2', 18, t, '0 0 4px')}</div>${x}</section>`;
  const settings = (s = DEF, replay = false) => `${sub('設定')}<main style="padding-top: 20px">${group('表示', val('push', 'theme', 'テーマ', THEMES[s.theme].name) + val('cycle', 'size', '文字の大きさ', s.size))}${group('更新', val('cycle', 'every', '新着を確認する間隔', s.every) + sw('wifi', 'Wi-Fi のときだけ確認する', s.wifi) + val('cycle', 'notify', '通知', s.notify))}${group('AI', sw('digest', '今日のまとめを作る', s.digest) + val('soon', '', 'APIキー', '設定済み') + val('soon', '', '興味のメモ<span style="display: block; margin-top: 2px; font-size: 13px; line-height: 1.6; color: ' + v('mut') + '">AndroidとKotlinが中心。CIの時短と、AIに仕事を任せる工夫も読みたい。</span>').replace('min-height: 56px; border: 0; padding: 0', 'min-height: 56px; border: 0; padding: 10px 0'))}${group('データ', val('soon', '', 'OPMLで書き出す') + val('soon', '', 'プライバシーポリシー') + (replay ? val('reset', '', 'プロトタイプを最初からやり直す') : ''))}</main>`;

  function mini(k) {
    const t = THEMES[k], b = (c, x) => `<span style="display: block; background: ${c}; ${x}"></span>`;
    return `<span aria-hidden="true" style="flex: none; width: 96px; height: 124px; box-sizing: border-box; padding: 8px; background: ${t.bg}; box-shadow: inset 0 0 0 1px ${t.hair}; display: flex; flex-direction: column; gap: 5px">${b(t.ink, 'width: 38px; height: 7px')}${b(t.co, 'height: 32px')}${b(t.ink, 'height: 5px; width: 90%')}<span style="flex: 1; display: grid; grid-template-columns: 1fr 1fr; grid-template-rows: 1fr 1.4fr; gap: 4px">${b(t.ye, 'grid-row: span 2')}${b(t.ai, '')}${b(t.bl, '')}</span></span>`;
  }
  const theme = (s = DEF) => `${sub('テーマ')}<main style="padding: 20px 16px 28px"><div role="radiogroup" aria-label="テーマ">${Object.entries(THEMES).map(([k, t]) => `<button role="radio" aria-checked="${s.theme === k}" data-act="theme" data-id="${k}" style="width: 100%; display: flex; align-items: center; gap: 16px; padding: 12px; margin-bottom: 12px; border: 0; background: ${s.theme === k ? v('band') : 'transparent'}; box-shadow: inset 0 0 0 ${s.theme === k ? `3px ${v('co')}` : `1px ${v('hair')}`}; color: inherit; text-align: left">${mini(k)}<span style="flex: 1; min-width: 0">${h('span', 19, t.name, '0; display: block')}<span style="display: block; margin-top: 4px; font-size: 13px; line-height: 1.65; color: ${v('mut')}">${t.note}</span></span></button>`).join('')}</div>${sw('auto', '端末がダークモードのときはダークにする', s.auto)}</main>`;

  const FT = 'padding: 0 10px; font-size: 14px; white-space: nowrap'; // 記事の下の3つのボタン
  const P = x => `<p style="margin: 0 0 20px; font-size: calc(16px * var(--fs, 1)); line-height: 1.95">${x}</p>`;
  function article(id, { isSaved = false } = {}) {
    const x = byId[id], rel = id === 'kotlin' ? ['gradle', 'shared'] : ARTICLES.filter(y => !y.memo && y.id !== id && y.cat === x.cat).slice(0, 2).map(y => y.id);
    return `<header class="ah" style="flex: none; position: relative; display: flex; align-items: center; padding: 4px; border-bottom: 1px solid ${v('hair')}">${ib('戻る', 'back', 'back')}<span style="flex: 1; font-size: 14px; font-weight: 800">${x.cat}</span><button class="bm" aria-label="あとで読む" aria-pressed="${isSaved}" data-act="save" data-id="${id}" style="width: 48px; height: 48px; flex: none; border: 0; padding: 0; background: transparent; color: inherit; display: flex; align-items: center; justify-content: center">${svg('save', 22, 2, isSaved ? v('co') : 'none')}</button>${ib('共有', 'share', 'soon')}<i class="prog" style="position: absolute; left: 0; right: 0; bottom: -1px; height: 4px; background: ${v('co')}; transform: scaleX(0); transform-origin: 0 0"></i></header>
<main class="read"><div class="fade" style="padding: 20px 20px 18px"><h1 style="margin: 0 0 14px; font-size: 30px; line-height: 1.32; font-weight: 800; letter-spacing: -0.01em">${x.title}</h1><div style="border-top: 3px solid ${v('ink')}; padding-top: 8px; display: flex; justify-content: space-between; gap: 12px; font-size: 13px; line-height: 20px"><b>${x.src}</b><span style="color: ${v('mut')}">${x.at}　約${x.m}分</span></div></div>
<div class="hero">${art(x.art, x.c, 390, 190)}</div>
<div class="fade" style="padding: 22px 20px 8px"><p style="margin: 0 0 20px; font-size: calc(18px * var(--fs, 1)); line-height: 1.75; font-weight: 700">${x.lead}</p>${x.body.map(P).join('')}<blockquote style="margin: 8px 0 26px; padding: 14px 0; border-top: 3px solid ${v('ink')}; border-bottom: 1px solid ${v('ink')}; font-size: 22px; line-height: 1.5; font-weight: 800">${x.quote}</blockquote>${h('h2', 20, x.h, '0 0 10px')}${P(x.end)}<p style="margin: 0 0 16px; font-size: 12px; line-height: 18px; color: ${v('mut')}">見本の記事です。</p></div>
${rel.length ? `<section class="fade" style="padding: 16px 20px 8px; background: ${v(x.c === 'ye' ? 'bl' : 'ye')}; color: ${T}">${h('h2', 18, id === 'kotlin' ? '同じ話題の記事' : `${x.cat}の記事`, '0 0 2px')}${rel.map((r, i) => a('jump', r, `padding: 12px 0; ${i < rel.length - 1 ? `border-bottom: 1px solid ${T}` : ''}`, h('h3', 15, byId[r].title, '0 0 4px') + meta(byId[r].src, byId[r].t, T))).join('')}</section>` : ''}</main>
<footer class="fade" style="flex: none; display: grid; grid-template-columns: auto auto 1fr; gap: 8px; padding: 12px 16px 16px; background: ${v('bg')}">${btn('元のサイト', 'soon', false, '', FT)}${btn('Claudeで話す', 'talk', false, '', FT)}${btn('次の記事へ', 'next', true, id, FT)}</footer>`;
  }
  const memo = () => { const x = byId.memo; return `<div class="ahw" style="flex: none; background: ${v('ai')}; color: #FFFFFF"><header style="display: flex; align-items: center; padding: 4px">${ib('戻る', 'back', 'back')}<span style="flex: 1; font-size: 14px; font-weight: 800">今日のまとめ</span></header></div>
<main class="read"><div style="padding: 8px 20px 26px; background: ${v('ai')}; color: #FFFFFF"><div class="fade" style="font-size: 13px; line-height: 20px; color: ${v('vi')}; font-weight: 700">${x.at}</div><h1 class="fade" style="margin: 6px 0 10px; font-size: 30px; line-height: 1.32; font-weight: 800">${x.title.replace('、', '、<br>')}</h1><p class="fade" style="margin: 0; font-size: 15px; line-height: 1.75">${x.lead}</p></div>
${x.picks.map(([id, why], i) => a('pick', id, `padding: 20px; background: ${v(['ye', 'bl', 'gr'][i])}; color: ${T}`, `${h('h2', 20, byId[id].title, '0 0 8px', 1.4)}<span style="display: block; margin-bottom: 10px; font-size: 15px; line-height: 1.75">${why}</span>${meta(byId[id].src, `約${byId[id].m}分`, T)}`, 'idea')).join('')}
<p class="fade" style="margin: 0; padding: 18px 20px; font-size: 13px; line-height: 1.7; color: ${v('mut')}">興味のメモと、最近読んだ記事をもとにClaudeが選びました。興味のメモは「設定」で変えられます。</p></main>
<footer class="fade" style="flex: none; display: grid; padding: 12px 16px 16px; background: ${v('bg')}">${btn('次の記事へ', 'next', true, 'memo')}</footer>`; };

  const srcOf = sel => ['Zenn トレンド', 'Qiita 人気の記事', 'はてなブックマーク テクノロジー', ...TOPICS.filter(t => sel.includes(t[0])).flatMap(t => t[2])];
  const topic = ([n, c], on) => `<button class="topic" data-act="topic" data-id="${n}" aria-pressed="${on}" style="height: 64px; border: 0; padding: 0 14px; background: ${on ? v(c) : v('band')}; color: ${on ? T : v('mut')}; font-size: 17px; font-weight: 800; text-align: left; display: flex; align-items: center; justify-content: space-between"><span>${n}</span><span class="ck" style="opacity: ${on ? 1 : 0}">${svg('check', 20, 3)}</span></button>`;
  const onboarding = (sel = ['Android', 'Web', 'AI']) => `<main style="padding: 26px 16px 20px"><div class="in" style="font-size: 20px; line-height: 28px; font-weight: 800; letter-spacing: -0.04em">Coranto</div><h1 class="in" style="margin: 14px 0 10px; font-size: 36px; line-height: 1.28; font-weight: 800; letter-spacing: -0.02em">技術の新着を、<br>ひとつの紙面で。</h1><p class="in" style="margin: 0 0 22px; font-size: 15px; line-height: 1.75; color: ${v('mut')}">読みたい分野を選ぶと、おすすめのソースを入れておきます。あとから変えられます。</p><div class="topics" style="display: grid; grid-template-columns: minmax(0, 1fr) minmax(0, 1fr); gap: 10px">${TOPICS.map(t => topic(t, sel.includes(t[0]))).join('')}</div><div class="in" style="border-top: 3px solid ${v('ink')}; margin-top: 26px; padding-top: 10px">${h('h2', 16, '入れておくソース', '0 0 4px')}<p class="srclist" style="margin: 0; font-size: 14px; line-height: 1.8">${srcOf(sel).join('、')}</p></div></main><footer class="in" style="flex: none; display: grid; grid-template-columns: 1fr 1.4fr; gap: 8px; padding: 12px 16px 16px; background: ${v('bg')}">${btn('OPMLを使う', 'soon')}${btn('はじめる', 'start', true)}</footer>`;

  const UI = { THEMES, ARTICLES, byId, SOURCES, RECO, TOPICS, CATS, ALL, DEF, T, v, esc, svg, art, h, meta, front, pick, feed, tabs, nav, home, saved, sources, srcRow, add, settings, theme, article, memo, onboarding, topic, srcOf };
  if (typeof module !== 'undefined') module.exports = UI; else root.UI = UI;
})(typeof window === 'undefined' ? globalThis : window);

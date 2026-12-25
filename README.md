# Coranto

技術記事を、新聞の紙面のように並べて読む Android アプリ。推薦も広告もなく、自分で選んだフィードの新着を新しい順に届ける。自前のサーバーやアカウントはない。

Android 10 以上。1.0.0 はまだリリースしていない。

## できること

- 新着を大小の面で組んだ紙面、1列の新着一覧、分野ごとのタブで読む
- 記事をアプリの中で読み、左へめくって次の記事へ進む
- 「あとで読む」への保存と既読。左右に動かす操作、記事画面のしおりが使える
- ソースの追加（URL、ほかのアプリからの共有、おすすめ、OPML）と OPML の書き出し
- テーマ、文字の大きさ、更新の間隔、通知の設定
- 今日のまとめと「Claudeで話す」（下の「AI を使うとき」を参照）

変更の一覧は [CHANGELOG.md](CHANGELOG.md)。

## 入れ方

ストアでは配っていないので、自分でビルドして入れる。

1. [mise](https://mise.jdx.dev/) を用意し、このリポジトリで `mise install` を実行する
2. 署名の鍵を `~/.coranto/release.jks` に作る。例：

   ```sh
   mkdir ~/.coranto
   keytool -genkeypair -v -keystore ~/.coranto/release.jks -alias coranto -keyalg RSA -keysize 2048 -validity 10000
   ```

3. 同じ場所に `signing.properties` を置く

   ```properties
   storePassword=鍵ストアのパスワード
   keyAlias=coranto
   keyPassword=鍵のパスワード
   ```

   パスワードを 1Password に置くときは、値を `op://保管庫/項目/フィールド` の参照にする

   ```properties
   storePassword=op://Private/Coranto/storePassword
   keyAlias=coranto
   keyPassword=op://Private/Coranto/keyPassword
   ```

4. 端末を USB デバッグでつなぎ、`mise run release` を実行する。1Password の参照を使うときは、[1Password CLI](https://developer.1password.com/docs/cli/) を通して実行する

   ```sh
   op run --env-file="$HOME/.coranto/signing.properties" -- mise run release
   ```

鍵とパスワードはリポジトリに入れない。鍵をなくすと、入れたアプリに上書きできなくなる。

## AI を使うとき

AI の機能を設定しなくても、リーダーとしてはすべて使える。

### 今日のまとめ

「設定」の AI で、自分の Claude API キー（Anthropic の Claude Console で発行）を入れてオンにする。料金はキーの持ち主にかかる。念のため、Claude Console 側でも利用上限を決めておく。

オンの間は、7時以降の更新のときに、1日1回 Anthropic の API（モデルは `claude-haiku-5-5`）へ次のものを送る。失敗した場合は、次の更新で1回だけやり直すことがある。

- アプリに固定で持っている指示文
- 「興味のメモ」に書いた文（500字まで）
- 最近読んだか保存した記事の**題名**（30件まで）
- 前回のまとめより後（初回は直近24時間）に届いた記事の**番号・出典の名前・題名**（新しい順に200件まで。3件未満なら送らない）

記事の本文、要約、URL は送らない。API キーは端末の鍵で暗号化して保存し、バックアップの対象に含めない。

### Claudeで話す

記事画面のボタンを押すと、その記事の**題名と URL** を Claude アプリへ渡す（入っていなければ、共有先を選ぶ画面を出す）。API キーは使わない。送信するかは、渡した先で自分が決める。

## 開発

始め方、コマンド、テスト、守ることは [AGENTS.md](AGENTS.md)。

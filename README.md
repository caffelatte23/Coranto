# Coranto

技術記事を、画像つきのカードで流し見する Android アプリ。記事は元のサイトで開く。推薦も広告もなく、自分で選んだフィードの新着を新しい順に届ける。自前のサーバーやアカウントはない。

Android 10 以上。1.0.0 はまだリリースしていない。

## できること

- 新着を、画像つきの大きなカードと小さな行で流し見する。分野のチップで絞れて、引くと更新する
- 記事を押すと、元のサイトをブラウザの画面（Custom Tabs）で開く
- 「あとで読む」への保存と既読。記事を長押しするとメニュー、ホームでは左右に動かす操作も使える
- ソースの追加（URL、ほかのアプリからの共有、おすすめ、OPML）と OPML の書き出し
- 届いた記事を言葉で探す（題名・要約・出典の文字の一致）
- テーマ、文字の大きさ、更新の間隔、通知の設定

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

いまのアプリに、Claude へ何かを送る機能はなく、API キーの設定もない。探すのは端末の中の文字の一致だけで、通信しない。記事の長押しメニューの「Claudeで話す」は、題名と URL を Claude アプリへ渡すだけで、送るのは自分。

## 開発

始め方、コマンド、テスト、守ることは [AGENTS.md](AGENTS.md)。

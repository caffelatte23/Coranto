# Coranto

技術記事を、画像つきのカードで流し見するアプリ。記事は元のサイトで開く。紙面で作った v0.1.0 からの作り替えの途中で、コードには古い画面が残っている。Android専用（最低 Android 10）、Kotlin + Jetpack Compose。Android Studio は使わず、Gradle Wrapper とコマンドラインで開発する。

## 資料

作業の前に、該当する Issue と、そこから参照されている資料を読む。

- 作業の単位: GitHub の Issue（Task N ＝ Issue #N、マイルストーン v1.0.0）。手順・型・テストは Issue にある
- `docs/plans/v2.md` — 全 Task に共通する決まり、順番、設計書に足した決めごと（`v1.md` は紙面で作ったときの計画）
- `docs/detailed-design.md` — DB・取得・カードの並べ方・探す・画面の細部
- `docs/basic-design.md` — 機能の範囲、配色と文字、動き、非機能要件
- `docs/design/screens/` — 全画面の見本の画像。見た目はこれを正とする
- `docs/design/prototype/` — 動きの見本。`index.html` をブラウザで開く。動きの値は `app.js`

## コマンド

ツールは `mise.toml` で揃える。最初に `mise install` と `hk install` を実行する。

- `mise run check` — 整形・detekt・Android Lint・単体テスト・カバレッジ・e2e のコンパイル・リリース版のビルド・actionlint。警告もエラー扱い。CI も同じ `gradlew check` を回す
- `mise run format` — 整形
- `mise run e2e` — Gradle がエミュレータ（Pixel 6、Android 16）を作り、e2e を回して止める。実機はいらない。CI では回さない
- `mise run install` — 接続した端末にデバッグビルドを入れて起動
- `mise run release` — 署名したリリース版を接続した端末に入れて起動。鍵は `~/.coranto/release.jks`、署名設定は同じ場所の `signing.properties`

## テスト

全モジュールで JUnit 4 を使う。

| 層 | 置き場所 | 個別に実行 |
| --- | --- | --- |
| 純粋なロジック（JVM） | `core/src/test` | `gradlew :core:test` |
| DB・通信（Robolectric） | `data/src/test` | `gradlew :data:testDebugUnitTest` |
| 画面（Robolectric 上の Compose UI Test） | `app/src/test` | `gradlew :app:testDebugUnitTest` |
| 主要な操作の流れ（e2e） | `app/src/androidTest` | `mise run e2e` |

`gradlew :koverHtmlReport` で行カバレッジをまとめる。core は 98% 未満なら `check` が失敗する。

## 守ること

検査できる決まりはここに書かず、`config/detekt.yml`・`ConventionsTest`・Lint に足す。

- 仕様と食い違う実装をしない。仕様を変えるときは実装の前に確認し、合意したら `docs/` も同じ PR で更新する
- 画面を変えたら、テストだけでなく端末で動かして確かめる
- `develop` から `<type>/<kebab>` のブランチを切り、PR の宛先も `develop` にする
- フックを `--no-verify` で飛ばさない
- Issue のラベル `strict` はレビューを必ず挟む。`needs-human-review` は本人が確認するまでマージしない

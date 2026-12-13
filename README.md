# Mikan Home

Mikan Home は、Lawnchair 16-dev と Android Launcher3 を基盤に独自改変した Android 向けホームアプリです。アプリ名は **Mikan Home**、ランチャーの application ID は `io.github.mikan3nd.mikanhome`、付属アイコンパックは `io.github.mikan3nd.mikanhome.icons` です。

## 独立性と素材の方針

Mikan Home は Xiaomi と提携・承認・後援関係にない独立プロジェクトです。HyperOS および Xiaomi の名称・商標は各権利者に帰属します。本プロジェクトは、既存のホーム画面に見られる一般的な配置や操作パターンを参考にしながら、画面構成、配色、図形、アイコンを独自に設計しています。

Xiaomi のロゴ、公式アイコン、フォント、壁紙、画面画像、抽出素材は同梱しません。アイコンとウィジェットの図形は、このリポジトリで作成したベクター素材です。独自名称・素材・実装は権利リスク低減のための措置であり、法的紛争が起きないことを保証するものではありません。

## 主な機能

- 新規設定のホームグリッドは4列×6行です。アイコンは丸みのあるスクワークル形状とし、ホーム画面上のサイズは標準より約10%大きくしています。グリッドは設定から変更できます。
- ホーム画面は複数ページに対応します。アプリ一覧のアイコンを長押しして、ホーム画面や別ページへドラッグして配置できます。
- 付属の **Mikan Home Icons** は、電話、メッセージ、カメラ、写真、カレンダー、設定、ブラウザー、ファイル、メール、天気向けの独自ベクターアイコンを含みます。ランチャーと別のAPKです。
- 時計・日付・都市別の現在天気を表示するホーム画面ウィジェットを追加できます。都市名はユーザーが手入力します。端末の位置情報権限は使いません。
- 2×2のアプリショートカットウィジェットでは最大4個のアプリを選べます。各タイルを押すと、そのアプリを直接起動します。
- フォルダの内容は2×2を既定にし、背景を半透明にして角を大きく丸めています。アプリドロワーやシステムブラーの表示はAndroidバージョン、端末、Quickstepの対応状況によって異なります。半透明表示と実際のブラーは同一ではありません。

## APKのインストール

[GitHub Releases](https://github.com/mikan3nd/mikan-home-launcher/releases) から `Mikan-Home` APKを入手してください。アイコンパックを使う場合は、同じリリースの `Mikan-Home-Icons` APKもインストールします。ランチャーの「一般設定」→「アイコンパック」から適用できます。

各GitHub Actions実行では一時的な署名鍵を新しく作成します。同じリリースのAPK同士は署名が一致しますが、別実行で作成したAPKへ更新する場合は、既存アプリをアンインストールしてから新しいAPKを入れてください。署名鍵を固定した更新配布は設定していません。

## 天気データとプライバシー

都市名から座標を検索し、現在の気温と天気コードを取得するために [Open-Meteo Geocoding API](https://open-meteo.com/en/docs/geocoding-api) と [Forecast API](https://open-meteo.com/en/docs) を利用します。端末の位置情報は読み取りません。入力した都市名と検索結果の座標は天気更新時にOpen-Meteoへ送られます。利用条件はOpen-Meteoの最新の規約を確認してください。

## ビルド

Lawnchair 16-dev のGradle wrapperを使います。必要な環境は JDK 21、Android SDK Platform 37 extension 2、Build Tools 37.0.0 です。

```bash
./gradlew assembleLawnWithQuickstepGithubRelease
./gradlew :mikanhome-icons:assembleRelease
```

`.github/workflows/release_apk.yml` は `main` へのpushと手動実行で、署名済みランチャーAPKとアイコンパックAPKをビルドし、GitHub Releaseへ添付します。

## ライセンスと帰属

本リポジトリはLawnchairおよびAndroid Launcher3を基盤とし、複数のライセンス表示を含みます。上流の `LICENSE.txt` と既存の著作権表示はそのまま保持しています。各ファイルにあるライセンス表示を確認してください。GPL-3.0の上流ソース向けライセンス本文は `COPYING-GPL-3.0` に収録しています。新規作成したMikan Homeのコードとベクター素材は、各ファイルの SPDX 表示に従います。

- [Lawnchair 16-dev](https://github.com/LawnchairLauncher/lawnchair/tree/16-dev)
- [Lawnchair のライセンス本文](https://raw.githubusercontent.com/LawnchairLauncher/lawnchair/16-dev/LICENSE.txt)
- [調査した公開仕様と出典](docs/RESEARCH_SOURCES.md)

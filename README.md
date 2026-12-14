# Mikan Home

Mikan Home は、Lawnchair 16-dev と Android Launcher3 を基盤に独自改変した Android 向けホームアプリです。アプリ名は **Mikan Home**、ランチャーの application ID は `io.github.mikan3nd.mikanhome`、付属アイコンパックは `io.github.mikan3nd.mikanhome.icons` です。

## 独立性と素材の方針

Mikan Home は Xiaomi と提携・承認・後援関係にない独立プロジェクトです。Xiaomi、MIUI、HyperOS の名称は参考対象を説明する目的でのみ記載し、それぞれの商標は各権利者に帰属します。独自のアプリ名、application ID、配色、画面構成、図形、アイコンを用い、Xiaomi公式アプリと誤認させる表示をしません。

本プロジェクトは Lawnchair 16-dev と Android Launcher3 を基盤にしています。Xiaomi純正ランチャーのAPK、コード、リソースは流用・同梱しません。Xiaomi、MIUI、HyperOS のロゴ、公式アイコン、フォント、壁紙、スクリーンショット、抽出素材も同梱しません。アイコンやウィジェットの図形は独自配色を使い、このリポジトリで作成したベクター素材です。

既存ホーム画面の一般的な配置や操作パターンだけを参考にし、固有の画面画像や公式素材を複製しません。これらの方針は権利リスクを下げるためのもので、法的紛争が起きないことを保証するものではありません。

## 主な機能

- **3.1.0:** 時計・天気ウィジェットに専用の更新ボタンを追加しました。都市を変更せずに天気を再取得でき、連続操作で古い結果が新しい表示を上書きしないようにしています。
- **3.0.1:** 歌詞通知リスナーのMediaSession処理を専用バックグラウンドスレッドへ移し、再生中もランチャーや設定画面のUIスレッドを塞がないようにしました。大型フォルダのアプリ選択画面もバックグラウンド検索と仮想化リストに変更しました。
- **3.0.0:** ホーム画面のフォルダを長押しし、「大型フォルダにする」を選ぶと2×2に拡大できます。配置先に空きセルがない場合は変更せず、必要なスペースを案内します。再度長押しすれば1×1に戻せます。
- **3.0.0:** 「Mikan Home Stack」ウィジェットで時計・都市別天気・再生中の歌詞を切り替えられます。ウィジェット内の切り替えボタンをタップしてください。歌詞には既存の通知アクセス許可が必要です。
- **3.0.0:** 新規設定のスマートフォンではドックが5列になり、背景が半透明のカプセル表示になります。列数はドック設定で変更できます。ホーム画面設定にドロワーを使わない「Lawn Deck」レイアウトの選択肢も表示されます。


- **既存機能:** ホーム画面の「Mikan Home Lyrics (Beta)」Widgetで、SpotifyまたはApple Music（Android版）の再生曲情報からLRCLIBを検索し、同期歌詞は現在行の前後とともに再生位置へ追従して表示します。同期データがない場合は、通常歌詞を表示します。
- 新規設定のホームグリッドは4列×6行です。アイコンは丸みのあるスクワークル形状とし、ホーム画面上のサイズは標準より約10%大きくしています。グリッドは設定から変更できます。
- ホーム画面は複数ページに対応します。アプリ一覧のアイコンを長押しして、ホーム画面や別ページへドラッグして配置できます。
- 付属の **Mikan Home Icons** は、電話、メッセージ、カメラ、写真、カレンダー、設定、ブラウザー、ファイル、メール、天気向けの独自ベクターアイコンを含みます。ランチャーと別のAPKです。
- 時計・日付・都市別の現在天気を表示するホーム画面ウィジェットを追加できます。都市名はユーザーが手入力します。端末の位置情報権限は使いません。
- 従来の2×2アプリショートカットウィジェットでは最大4個のアプリを選び、各タイルから直接起動できます。通常フォルダの拡大機能とは別のウィジェットです。
- フォルダの内容は2×2を既定にし、背景を半透明にして角を大きく丸めています。アプリドロワーやシステムブラーの表示はAndroidバージョン、端末、Quickstepの対応状況によって異なります。半透明表示と実際のブラーは同一ではありません。

## APKのインストール

[GitHub Releases](https://github.com/mikan3nd/mikan-home-launcher/releases) から `Mikan-Home` APKを入手してください。アイコンパックを使う場合は、同じリリースの `Mikan-Home-Icons` APKもインストールします。ランチャーの「一般設定」→「アイコンパック」から適用できます。

GitHub ActionsはGitHub Secretsに登録した固定の署名鍵を使い、ランチャーとアイコンパックのAPKに署名します。以前の一時鍵で署名したAPKから移行するときは、最初の一度だけ旧版をアンインストールしてください。その後のReleaseは同じアプリへ上書き更新できます。

歌詞Widgetを追加するときに、Androidの「通知へのアクセス」で **Mikan Home Lyrics (Beta)** を許可してください。再生情報はSpotify (`com.spotify.music`) と Apple Music (`com.apple.android.music`) だけを対象にし、他アプリの通知文は歌詞機能で処理しません。通知アクセスはOS設定からいつでも取り消せます。

## 天気データとプライバシー

都市名から座標を検索し、現在の気温と天気コードを取得するために [Open-Meteo Geocoding API](https://open-meteo.com/en/docs/geocoding-api) と [Forecast API](https://open-meteo.com/en/docs) を利用します。端末の位置情報は読み取りません。入力した都市名と検索結果の座標は天気更新時にOpen-Meteoへ送られます。

歌詞検索は [LRCLIB API](https://lrclib.net/docs) を使い、再生中の曲名、アーティスト名、利用可能な場合はアルバム名と再生時間を検索リクエストに含めます。音声データや再生履歴は送信しません。リクエストにはアプリ名を示すUser-Agentを付け、LRCLIBのレート制限応答では自動連続再試行をしません。歌詞はLRCLIBの収録状況とプレイヤーのMediaSession情報に依存し、未登録の曲や情報が取れない再生では表示されない場合があります。通信先の利用条件を確認してください。

## ビルド

Lawnchair 16-dev のGradle wrapperを使います。必要な環境は JDK 21、Android SDK Platform 37.2 (`platforms;android-37.2`)、Build Tools 37.0.0 です。Mikan Homeの正式版バージョンは `3.1.0` です。

```bash
./gradlew assembleLawnWithQuickstepGithubRelease
./gradlew :mikanhome-icons:assembleRelease
```

`.github/workflows/release_apk.yml` は `main` へのpushと手動実行で、署名済みランチャーAPKとアイコンパックAPKをビルドし、GitHub Releaseへ添付します。

## ライセンスと帰属

本リポジトリには複数のライセンスが適用されます。ファイルごとのライセンス表示と著作権表示を確認してください。上流から保持した `LICENSE.txt` は Apache License 2.0 の本文です。これは変更せず、各ソースファイルに元からある著作権、ライセンス、帰属表示も保持します。GPL-3.0が適用される上流ソース向けの本文は `COPYING-GPL-3.0` に収録しています。

既存ソースを変更したファイルには、元の表示を残したうえで変更内容と日付を記載します。新しいソースファイルには、適用するライセンスを SPDX 表示で明記します。配布するAPKの対応ソースは、この公開リポジトリで確認できます。

- [Lawnchair 16-dev](https://github.com/LawnchairLauncher/lawnchair/tree/16-dev)
- [Lawnchair のライセンス本文](https://raw.githubusercontent.com/LawnchairLauncher/lawnchair/16-dev/LICENSE.txt)
- [調査した公開仕様と出典](docs/RESEARCH_SOURCES.md)

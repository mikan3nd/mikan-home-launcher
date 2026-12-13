# 調査した公開仕様と出典

調査日: 2026-12-14

この資料は、ベースコードのライセンスと公開されているホーム画面の一般的な操作例を追跡できるようにするものです。公式画像・ロゴ・フォントや抽出素材をアプリ素材として利用する許諾を示すものではありません。Mikan Homeのベクター素材は本リポジトリで独自に作成します。

## ベースコードとライセンス

Lawnchairの`16-dev`ブランチはこのアプリのコード基盤です。上流のREADMEはLawnchair 16がAndroid 16版Launcher3に基づく開発版と説明しています。[1] 上流リポジトリの`LICENSE.txt`を保持し、上流ファイルの個別著作権・ライセンス表示も変更しません。[2] GPL-3.0等の個別ライセンス表示があるソースには、その表示と対応ライセンス本文を保持します。

## 公開されているホーム画面操作の参考情報

Xiaomiのサポートページは、ホーム画面の標準／Denseレイアウトなど、レイアウト設定の例を案内しています。[3] 公式ウィジェット記事はホーム画面からウィジェットを追加する手順を説明しています。[4] HyperOS 3の概要ページはホーム画面やウィジェットを含むUI機能を紹介しています。[5] Mikan Homeではこうした一般的な機能カテゴリだけを参考にし、固有の画面画像、アイコン、ロゴ、フォント、壁紙を複製しません。

## 天気ウィジェット

都市検索にはOpen-Meteo Geocoding APIを使い、緯度・経度の検索結果をForecast APIへ渡して現在の気温と天気コードを取得します。[6] ウィジェットは都市名をユーザーから受け取り、端末の位置情報権限を要求しません。

## Beta歌詞ウィジェット

LRCLIBの安定APIでは、`GET /api/get` に曲名とアーティスト名を渡し、アルバム名と再生時間を加えると一致精度が上がります。再生時間の一致幅は概ね±2秒です。未一致時は`GET /api/search`で検索し、曲名・アーティスト名を照合します。[9] APIキーは不要ですが、アプリ名とプロジェクトURLを含むUser-Agentが必要です。429応答では`Retry-After`を尊重し、連続再試行しません。[9]

歌詞BetaはAndroidの通知アクセスをユーザーが明示許可した後、SpotifyとApple Music for Androidの再生メディア情報を参照します。曲名、アーティスト名、取得できた場合はアルバム名と長さをLRCLIBへ送ります。音声自体や他アプリの通知文は歌詞検索へ送りません。

## Androidビルド環境

プロジェクトは `compileSdk` をAndroid 17 QPR2のSDK 37.2に設定し、`targetSdk` は37を使います。[7] Android公式のSDK Manager資料は、導入するパッケージをSDK-style pathで指定すると説明しています。[8] CIでは `platforms;android-37.2` と、プロジェクトのBuild Tools指定 `build-tools;37.0.0` を導入します。

## References

[1]: https://github.com/LawnchairLauncher/lawnchair/tree/16-dev "Lawnchair 16-dev source"
[2]: https://raw.githubusercontent.com/LawnchairLauncher/lawnchair/16-dev/LICENSE.txt "Lawnchair LICENSE.txt"
[3]: https://www.mi.com/global/support/faq/details/KA-539390/ "Xiaomi support FAQ on home screen layout"
[4]: https://www.mi.com/global/support/article/KA-33142/ "Xiaomi support article on widgets"
[5]: https://www.mi.com/ae-en/hyperos/ "Xiaomi HyperOS 3 overview"
[6]: https://open-meteo.com/en/docs/geocoding-api "Open-Meteo Geocoding API and Forecast API documentation"
[7]: https://developer.android.com/blog/posts/android-17-qpr-2-is-live-in-aosp "Android 17 QPR2 (SDK 37.2) and minorApiLevel build configuration"
[8]: https://developer.android.com/tools/sdkmanager "Android SDK Manager package path documentation"
[9]: https://lrclib.net/docs.md "LRCLIB API documentation: client identification, rate limits, lyrics lookup and search"

# 牌効率トレーナー (Mahjong Efficiency Trainer)

手牌を入力すると、**全ての打牌候補**についてシャンテン数・受け入れ枚数・受け入れ牌を計算して、
良い順に並べて表示する Android アプリです。牌効率の練習・検討用。

```
■ 最善の打牌: 東  → テンパイ / 受け入れ 4枚

打牌候補（良い順）
◎ 打 東   テンパイ / 4枚
    3p(4)
・ 打 1p  一向聴 / 20枚
    1p(4) 2p(3) 3p(4) 4p(4) 9s(2) 東(3)
・ 打 2p  一向聴 / 16枚
    1p(3) 2p(4) 3p(4) 9s(2) 東(3)
```

## このアプリがしないこと

- **ネットワーク通信をしない**（`AndroidManifest.xml` に権限を一切宣言していない）
- **画面キャプチャ・画面録画・他アプリの上への重ね表示をしない**
- 他のアプリの状態を読まない。入力は自分でタップした手牌だけ

対局中のゲーム画面を読み取って指示を出す用途には使えません。
牌譜検討や、自分で手牌を入力して「どれを切るのが広いか」を確認する練習に使ってください。

## 機能

- 牌は画像ファイルではなく `TileDrawable` がその場で描画（萬子は漢数字、筒子は丸、索子は竹、字牌は文字）。
  どの画面解像度でもぼやけず、APKも小さい
- 34種の牌をタップして手牌入力（同一牌4枚まで、手牌枚数の上限チェックつき）。
  手牌の牌をタップすると1枚取り消せる
- 受け入れ牌も牌の絵と残り枚数で表示
- シャンテン数計算（一般形・七対子・国士無双を同時に判定して最小値）
- 鳴き0〜4面子に対応（鳴きがある場合は七対子・国士は対象外）
- 受け入れ牌とその残り枚数、合計受け入れ枚数
- 打牌候補のランキング（シャンテン数 → 受け入れ枚数 → 二段先の受け入れ）
- 「二段先の受け入れ」オプション: 有効牌を引いた後に最良の打牌をしたときの受け入れ枚数を
  残り枚数で重み付けして合計。受け入れ枚数が同じ候補を比べるときに使う
- ランダム手牌生成（練習用）

## 計算の中身

シャンテン数は「4面子1雀頭までの距離」を次の式で、全ての面子分解を探索して最小値を取ります。

```
シャンテン数 = 8 - 2*(面子数) - (面子候補の数) - (雀頭があれば 1)
制約: 面子数 + 面子候補の数 <= 4
```

戻り値は `-1` = 和了形、`0` = テンパイ、`1` = 一向聴 …。鳴いた面子は面子数に加算します。

受け入れ枚数は、34種それぞれを1枚加えてシャンテン数が減るかを調べ、減る牌について
`4 - 手牌内の枚数` を合計したものです。

### 正しさの検証方法

`app/src/test/java/.../ShantenTest.kt` に以下のテストが入っています。

- 和了形・テンパイ形・バラバラの手・鳴きあり手の固定ケース（手牌枚数も毎回アサート）
- **帰納的整合性テスト**: テンパイでない手は必ず
  「1枚入れ替えてシャンテン数がちょうど1減る形が存在し、それ以上は減らない」。
  これが全ての手で成り立てば、計算値は真の交換距離と一致します
- 実装とは独立に書いた和了判定器との照合（ランダム2万手で不一致0件）

## 制限

- **役・ドラ・点数を考慮しません**。純粋な牌効率（手が進む速さ）だけを見ます
- 受け入れ枚数は自分の手牌だけを引いた残り枚数です。他家の捨て牌・自分の捨て牌・
  ドラ表示牌で見えている分は差し引きません
- 守備（危険牌・ベタオリ）の判断は一切しません
- 赤ドラは通常の5として扱います

---

# GitHub で APK を作る手順

Android Studio を入れなくても、GitHub Actions がクラウドでビルドして APK を作ってくれます。
`.github/workflows/android.yml` がその設定ファイルです。

## 1. リポジトリを作る

GitHub にログインして **New repository** → 名前を `mahjong-trainer` などにして作成（Public でも Private でも可）。

## 2. ファイルを上げる

### git を使う場合

```bash
cd MahjongTrainer
git init
git add .
git commit -m "牌効率トレーナー 初版"
git branch -M main
git remote add origin https://github.com/<あなたのユーザー名>/mahjong-trainer.git
git push -u origin main
```

### ブラウザだけで済ませる場合

リポジトリの **Add file → Upload files** にフォルダごとドラッグ＆ドロップして Commit。
`.github/workflows/android.yml` を含むフォルダ構成をそのまま保ってください（階層が崩れるとビルドできません）。

## 3. ビルドを待つ

push すると自動でビルドが始まります。リポジトリの **Actions** タブを開くと
`Build APK` というワークフローが走っています（初回は5〜10分程度）。
手動で回したいときは Actions タブ → `Build APK` → **Run workflow**。

## 4. APK をダウンロード

push ごとに `latest` リリースが更新されるので、スマホのブラウザから次のリンクを開けば
そのまま最新のAPKがダウンロードできます（ログイン不要）。

**https://github.com/sasamiage/mahjong/releases/latest/download/app-debug.apk**

Actions の成果物から取る場合は次の手順でも取れます。

ワークフローの実行結果ページを開き、下の **Artifacts** にある
`mahjong-trainer-debug-apk` をクリックすると zip がダウンロードされます。
解凍すると `app-debug.apk` が入っています。

## 5. スマホに入れる

1. ダウンロードした `app-debug.apk` をスマホに転送（USB、クラウド、メール添付など）
2. ファイルをタップしてインストール
3. 「提供元不明のアプリ」「不明なアプリのインストール」の許可を求められたら、
   使用中のアプリ（ファイルマネージャやブラウザ）に対して許可する

debug 版の APK はデバッグ用の鍵で署名されています。自分の端末に入れて使うだけならこれで動きます。
Google Play に出す場合は下の署名つきビルドが必要です。

## 署名つき release APK を作る場合（任意）

1. ローカルで鍵を作る

```bash
keytool -genkey -v -keystore release.jks -keyalg RSA -keysize 2048 -validity 10000 -alias release
```

2. base64 にする

```bash
base64 -w0 release.jks > release.jks.b64   # macOS は base64 -i release.jks -o release.jks.b64
```

3. GitHub の **Settings → Secrets and variables → Actions** に登録

| Secret 名 | 中身 |
|---|---|
| `KEYSTORE_BASE64` | `release.jks.b64` の中身 |
| `KEYSTORE_PASSWORD` | keystore のパスワード |
| `KEY_ALIAS` | `release` |
| `KEY_PASSWORD` | 鍵のパスワード |

4. `app/build.gradle.kts` の `android { }` に署名設定を追加

```kotlin
signingConfigs {
    create("release") {
        val ks = file("${rootProject.projectDir}/release.jks")
        if (ks.exists()) {
            storeFile = ks
            storePassword = System.getenv("KEYSTORE_PASSWORD")
            keyAlias = System.getenv("KEY_ALIAS")
            keyPassword = System.getenv("KEY_PASSWORD")
        }
    }
}
buildTypes {
    release {
        isMinifyEnabled = false
        signingConfig = signingConfigs.getByName("release")
    }
}
```

5. ワークフローに次のステップを足す

```yaml
      - name: Decode keystore
        env:
          KEYSTORE_BASE64: ${{ secrets.KEYSTORE_BASE64 }}
        run: echo "$KEYSTORE_BASE64" | base64 -d > release.jks

      - name: Build release APK
        env:
          KEYSTORE_PASSWORD: ${{ secrets.KEYSTORE_PASSWORD }}
          KEY_ALIAS: ${{ secrets.KEY_ALIAS }}
          KEY_PASSWORD: ${{ secrets.KEY_PASSWORD }}
        run: ./gradlew :app:assembleRelease --no-daemon
```

`release.jks` と `*.b64` は `.gitignore` 済みです。**鍵とパスワードはリポジトリに入れないでください。**

## ローカルでビルドする場合

Android Studio で `MahjongTrainer` フォルダを開けばそのままビルドできます。
コマンドラインなら JDK 17 があれば Gradle 本体は wrapper が自動で用意します:

```bash
./gradlew :app:testDebugUnitTest   # ロジックのテスト
./gradlew :app:assembleDebug       # APK
# → app/build/outputs/apk/debug/app-debug.apk
```

## 構成

```
MahjongTrainer/
├── .github/workflows/android.yml   GitHub Actions のビルド設定
├── gradlew / gradle/wrapper/       Gradle 8.7 の wrapper
├── build.gradle.kts                AGP 8.5.2 / Kotlin 1.9.24
├── settings.gradle.kts
├── gradle.properties
└── app/
    ├── build.gradle.kts            compileSdk 34 / minSdk 24
    └── src/
        ├── main/
        │   ├── AndroidManifest.xml 権限の宣言なし
        │   ├── java/.../Tiles.kt        牌の定義・表記
        │   ├── java/.../TileDrawable.kt 牌の絵を描く Drawable
        │   ├── java/.../FlowLayout.kt   牌を折り返して並べるレイアウト
        │   ├── java/.../Shanten.kt      シャンテン数計算
        │   ├── java/.../Analyzer.kt     受け入れ・打牌候補の評価
        │   └── java/.../MainActivity.kt UI（コードで組み立て、XMLレイアウトなし）
        └── test/java/.../ShantenTest.kt テスト
```

## 動作環境

Android 7.0 (API 24) 以上。

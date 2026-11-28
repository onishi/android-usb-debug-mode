# Android USB Debug Mode

Android の「USB デバッグ」および「ワイヤレスデバッグ」を、アプリ画面とクイック設定タイルから切り替えるための検証用アプリです。  
`Settings.Global.ADB_ENABLED` および `adb_wifi_enabled` を更新するため、`WRITE_SECURE_SETTINGS` 権限が付与されたデバッグ環境での使用を前提としています。

一般ユーザー向けの安定機能ではなく、端末ごとの挙動差や OEM 実装の差異を確認するための検証用途を想定しています。

## 現在の仕様

- アプリ画面のスイッチで「USB デバッグ」および「ワイヤレスデバッグ」の ON/OFF を切り替える
- `WRITE_SECURE_SETTINGS` 権限の付与状態を表示する
- `ADB_ENABLED` および `adb_wifi_enabled` の読取値を表示する
- 切替後や、開発者向けオプション・タイルなどアプリ外で変更されたときも、再読込なしで表示を更新する
- 開発者向けオプションの設定画面を開く
- クイック設定タイルから「USB デバッグ」および「ワイヤレスデバッグ」の ON/OFF を切り替える
- クイック設定タイルの長押し、または設定パネルの導線からアプリを開く
- 操作結果は画面内の固定表示ではなく、トーストで通知する

## 対応環境

- `minSdk`: 26
- `targetSdk`: 36
- Kotlin / Android View ベースのシンプルな単一 Activity 構成

## 前提

1. Android 端末で「開発者向けオプション」を有効化します。
2. いったん USB デバッグを ON にして、PC と接続します。
3. アプリをインストールします。
4. 以下のコマンドを実行し、アプリに `WRITE_SECURE_SETTINGS` 権限を付与します。

```sh
adb shell pm grant com.onishi.androidusbdebugmode android.permission.WRITE_SECURE_SETTINGS
```

この権限が付与されていない場合、アプリ内のスイッチは無効化され、クイック設定タイルは「権限なし」として利用不可（unavailable）の状態になります。

## 画面構成

- 操作カード
  - USB デバッグ スイッチ
  - ワイヤレスデバッグ スイッチ
  - 開発者向けオプション ボタン
- 現在の状態カード
  - 状態チップ（「操作可能」または「権限付与待ち」を表示します）
  - `WRITE_SECURE_SETTINGS` 表示
  - `ADB_ENABLED` 表示
  - `adb_wifi_enabled` 表示
  - 再読込 ボタン

## クイック設定タイル

- タイル名は「USB デバッグ」および「ワイヤレスデバッグ」の2種類を用意しています。
- タップすると、現在の設定値（`ADB_ENABLED` または `adb_wifi_enabled`）から次の状態を計算して切り替えます。
- 設定値が `1` のときは `ACTIVE`、それ以外は `INACTIVE` となります。
- `WRITE_SECURE_SETTINGS` 権限が未付与のときは `UNAVAILABLE` となります。
- サブタイトルには「ON」「OFF」「権限なし」のいずれかが表示されます。
- manifest では `TOGGLEABLE_TILE` と `CATEGORY_CONNECTIVITY` を設定済みです。

端末によってはタイル metadata の反映が遅く、見た目やカテゴリが変わらない場合があります。その場合は一度タイルを外して再追加してください。

## 使い方

### アプリ画面

1. アプリを起動します。
2. `WRITE_SECURE_SETTINGS` が「付与済み」になっていることを確認します。
3. 「USB デバッグ」または「ワイヤレスデバッグ」スイッチを操作して切り替えます。
4. 必要に応じて「開発者向けオプション」を開き、実機側の実際の見え方を確認します。
5. 表示を更新したい場合は「再読込」を押します。

### クイック設定タイル

1. クイック設定パネルの編集画面を開きます。
2. 「USB デバッグ」または「ワイヤレスデバッグ」タイルを追加します。
3. タイルをタップして ON/OFF を切り替えます。
4. 必要に応じてタイルを長押しし、アプリ画面を開きます。

## 動作上の注意

- `ADB_ENABLED` や `adb_wifi_enabled` の読取値は、端末によって `0` 固定になったり取得に失敗したりすることがあります。
- Android 17 の Pixel などでは、アプリから読んだ `ADB_ENABLED` が実際の値に関係なく `0` になります。そのため、`USB_STATE` ブロードキャストの `adb` フラグが `true` のときは USB デバッグ ON とみなして表示します（USB ケーブル未接続時は補正できない場合があります）。
- USB デバッグやワイヤレスデバッグを OFF にすると、現在の adb 接続が切断される可能性があります。
- 再度 ON に戻しても、即座に接続が復帰するとは限りません。
- `Settings.Global.putInt()` の実行に成功した場合でも、OEM の実装によっては実際のデバッグ状態に反映されないことがあります。
- `WRITE_SECURE_SETTINGS` 権限は通常アプリには付与できないため、adb 経由での手動付与が必須となります。
- Android のバージョンや OEM の実装により、今後アプリの挙動が変わる可能性があります。

## 開発

### ビルド

```sh
env GRADLE_USER_HOME=$PWD/.gradle ./gradlew assembleDebug --console=plain
```

### テスト

```sh
env GRADLE_USER_HOME=$PWD/.gradle ./gradlew test --console=plain
```

### 実機インストール

```sh
adb install -r app/build/outputs/apk/debug/app-debug.apk
```

## 関連ファイル

- `app/src/main/java/com/onishi/androidusbdebugmode/MainActivity.kt`
- `app/src/main/java/com/onishi/androidusbdebugmode/UsbDebugController.kt`
- `app/src/main/java/com/onishi/androidusbdebugmode/UsbDebugTileService.kt`
- `app/src/main/res/layout/activity_main.xml`
- `app/src/main/AndroidManifest.xml`
- `docs/usb-debug-toggle.md`

# USB デバッグ切替テストアプリ

このアプリは `Settings.Global.ADB_ENABLED` および `adb_wifi_enabled` の更新を試すための検証用です。一般配布向けの安定機能ではありません。

## 前提

1. Android 端末で「開発者向けオプション」を有効化します。
2. USB デバッグを有効にして、PC と接続します。
3. アプリをインストールします。
4. 以下のコマンドを実行し、アプリに権限を付与します。

```sh
adb shell pm grant com.onishi.androidusbdebugmode android.permission.WRITE_SECURE_SETTINGS
```

## 使い方

1. アプリ起動後に `WRITE_SECURE_SETTINGS` が「付与済み」になっていることを確認します。
2. 「USB デバッグ」または「ワイヤレスデバッグ」のスイッチを操作します。
3. 画面の表示と開発者向けオプション画面の挙動が連動しているか確認します。

## 注意

- `ADB_ENABLED` や `adb_wifi_enabled` の読取値は、端末によって常に `0` になることがあります。
- Android 17 の Pixel などでは、アプリから読んだ `ADB_ENABLED` が実際の値に関係なく `0` になります。そのため、`USB_STATE` ブロードキャストの `adb` フラグが `true` のときは USB デバッグ ON とみなして表示します（USB ケーブル未接続時は補正できない場合があります）。
- OFF に切り替えると、現在の adb 接続が切断される可能性があります。
- 端末や OEM の実装によっては、値の書き込みが無視される場合があります。
- Android の将来のバージョンで、アプリの動作が変わる可能性があります。

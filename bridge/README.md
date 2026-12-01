# bridge（ページの読み取り）の元

5 つのクライアント（Mac・Windows・Android・Electron・Linux）が、ぽっと通話のページから状態を読み取る JS は、**ここが元**です。

- `bridge.template.js`：全部の版に共通の部分。`//@@POST@@`（OS ごとの「アプリへ知らせる」1 行）と、`//@@EXTRA@@`（Android だけの追加）が、目印です。
- `extra.android.js`：Android だけの追加（接続の見張り）。

**直すときは、ここを直して、`python3 tools/sync_bridge.py` を動かす**と、各版のファイルが作り直されます。各版のファイルを、直接、直さないでください（次に動かしたとき、上書きされます）。

- `python3 tools/sync_bridge.py --check`：各版のファイルが、元と同じかを確かめる。
- `python3 tools/check_upstream.py`：potalk.app の最新のページに、読み取りが頼りにしている目印が全部あるかを確かめる。毎日、GitHub Actions（`.github/workflows/check-upstream.yml`）が動かして、欠けると失敗します（メールが届きます）。

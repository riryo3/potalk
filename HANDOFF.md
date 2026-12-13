# HANDOFF（potalk）

## 2026-12-14（Claude Code）— ぽっと通話 v0.16.36〜39 への追従

- **やったこと**
  - 上流（po-talk/po-talk.github.io）が v0.16.35 → v0.16.39 に更新。ロビーの一覧の作りが変わった：
    - 静かな部屋は「もっとみる（ほか N 部屋）」（`button.lobby-fold`）の線の下に畳まれ、畳み中は 1.5 部屋ぶん（`div.room-peek`）だけ見える。
    - 🔘（ぽちっと通話）の部屋は、既定では並ばない（`#lobbyPttOpt`・保存キー `pot-call-lobby-ptt`）。
  - `bridge/bridge.template.js` の `lobbyState` を直した：`button.room` だけを部屋として読む（`.lobby-fold` を部屋と読まない）。畳まれていたら開ける。🔘 は、保存が無いときだけ並べる側にする。
  - `tools/sync_bridge.py` で 5 つ（＋iOS）の bridge に配った。Mac・Android・iPhone 16 Pro には入れた。
- **決めたこと**
  - bridge は `bridge/` が元。各版のファイルは直接直さない（`tools/sync_bridge.py`）。
  - `tools/check_upstream.py` は、ID・クラス・差し込みの目印の「有無」だけを見る。**作りの意味が変わった（今回のような）ずれは、検出できない。**
- **次にやること**
  - S9 は adb が「unauthorized」（端末の確認ダイアログを許可する）。iPhone 12 Pro と iPad は未接続（`unavailable`）。つなぎ直してから入れる。
  - コミット・プッシュ・リリース（Mac 0.3.10・Windows 0.3.18・Android 0.1.19・Electron 0.0.43）は、まだ。
  - 発言権の申請（通話希望）が動かない件は、原因不明。どのクライアントで何が起きるかを、Ryota に聞く。
  - 上流 v0.16.38 の「話題タグの候補」、v0.16.39 の在室の `qs`（最後に話してからの秒数）は、まだ取り込んでいない。
- **注意**
  - `potalk-ios/` は別の人のフォルダ（このリポジトリに入れない）。
  - 中継（TURN）は、上流が Origin で制限している。完全ネイティブ化は `docs/native-core-plan.md`（保留）。

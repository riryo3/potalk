# 完全ネイティブ化の計画（ブラウザ部品を使わずに、直接つなぐ）

> 2026-12-02 の作業メモ。まだ、作り始めていません。決めたこと・分かったこと・これからの順番を書きます。

## 目的

いまのクライアント（Mac・Windows・Android・iOS・Electron・Linux）は、画面に出ないブラウザ部品の中で potalk.app のページを動かし、ページの HTML を読み取って、画面だけを作り直している。ページの見た目が変わるたびに読み取りがずれて、壊れる（2026-11〜12 に、招待リンク・話題タグ・お知らせ・部屋名で、実際に壊れた）。

→ **ブラウザ部品を使わずに、通信の約束事（Trystero と Nostr、WebRTC）を、そのまま実装して、公式のクライアントと、同じ部屋で話せるようにする。**

## 決めたこと（利用者の判断）

- **全部の版を、最初から、完全ネイティブにする。** 段階的に（まず JS の核をブラウザ部品の中で動かす案）は、選ばない。
- **中継（TURN）**：「中継を優先して、だめなときは直接」にしたい。→ 下の「中継の問題」を見る。

## 通信の層（上流 `docs/PROTOCOL.md` と Trystero 0.25.4 のコードから）

1. **Nostr のイベント**：公開リレー 7 本（`relay.primal.net` ほか・同時に 5 本）に、WebSocket でつなぐ。
   - イベントの種類（kind）は、`strToNum(topic, 10000) + 20000`。タグは `["x", topic]`。
   - 署名は、Schnorr（secp256k1）。ページごとに、使い捨ての鍵を作る。
   - 購読は `REQ`（`since` は今）、発信は `EVENT`。
2. **Trystero のシグナリング**：部屋ごとの topic（`appId`＝`kuramo-webrtc-call` と部屋 ID から決まる）に、参加の告知（announce）と、WebRTC の offer／answer を流す。offer／answer は、部屋の合言葉から作った鍵で暗号化される。
3. **WebRTC**：音声（Opus）と、データチャネル。
4. **データチャネル上の action の包み方**：Trystero の作法（action 名の長さ、分割、型）。
5. **ぽっと通話の action**：`presence`（ロビー）、`profile`、`meta`、`chat`、`react`、`nudge`・`bye`・`peers`、`bc`（配信者の署名した名簿）、`grant`、`tts`、`mail`、`oath`、`card`。
6. **音声**：MediaStream（Opus）。

## 中継の問題（要相談）

- 上流の TURN は、`https://pot-turn.itsuma-kuramoto.workers.dev/` が、**Origin ヘッダーが `https://potalk.app` のときだけ**、短命の資格情報を返す。
- ブラウザ以外のクライアントは、Origin を持たない。**Origin を名乗って取るのは、上流が「やめてください」と書いている。やらない。**
- 資格情報が取れないと、中継は使えない。**直接接続**になり、**自分の IP アドレスが、相手に見える。**（相手がブラウザなら、相手は中継を使い続けるので、ブラウザの人の IP は、見えない。）
- 上流は「将来、開発者ごとに API Key を発行し、Worker が確かめて資格情報を返す」と書いている。
- **進め方**：作る段階では、直接接続で動かす。画面に、「あなたの IP が相手に見えます」と出す。**中継を入れる口は、最初から設計に入れておく**（資格情報の取り先を、差し替えられるように）。並行して、作者に、Potalker 用の API Key を相談する（Issue の投稿は、利用者の確認のあと）。
- 別の道：自前の TURN（coturn や Cloudflare の有料枠）を持つ。費用と運用が要る。

## 作る範囲と、OS ごとの WebRTC

| OS | 言語 | WebRTC の部品 | 気になること |
|---|---|---|---|
| Mac・iOS | Swift | Google の WebRTC.framework（`stasel/WebRTC` の SwiftPM など） | Mac と iOS で、通信の核を共有できる |
| Android | Kotlin | `org.webrtc`（Google のビルド、または `stream-webrtc-android`） | 通話の常駐サービスとの兼ね合い |
| Windows | C# | libwebrtc の .NET 向けの部品は、公式が無い | **一番、難しい。** 候補：Rust の webrtc-rs（エコー消しなし）、自前ビルドの libwebrtc。要調査 |
| Electron・Linux | JS／C++ | Electron は Chromium の WebRTC がある | Electron は、核を JS で書ける。Linux（Qt）は更新終了 |

- **共通の核を、1 つの言語で書く案**（Rust など）：全 OS で、通信の核を 1 回だけ書ける。ただし、エコー消し・雑音消しが無い（webrtc-rs）のが、音質の面で重い。OS ごとの libwebrtc を使えば、エコー消しが付く。
- 当面の見立て：**Apple は Swift（Mac・iOS で共有）、Android は Kotlin、Windows は別途調査。** 各 OS の「通信の核」は、同じ設計（同じ状態・同じ指示の形）にして、画面側は、いまの `engine` の形（状態の JSON と、指示）を保つ。

## 順番

1. **調査と、最小の確認（Mac）**
   1. Trystero の `signal-handler`・`strategy`・`action-wire` を読み、Nostr 上の告知・offer／answer の形（暗号化を含む）と、action の包み方を、仕様にする。
   2. Swift で、**ロビーを見るだけ**（`__lobby__` に入って、`presence` を受け取る）。これは、公開サイトに、何も出さない。公式のロビーの一覧と、一致するかを、見る。
   3. **部屋に入る**：offer／answer、データチャネル、`profile`・`chat`・`meta`。ブラウザ（公式）の人と、ひとこと・名前が届く。
   4. **声**：Opus の送受信。
2. **全 action**：`react`・`nudge`・`peers`・`bc`・`grant`・`mail`・`card`・`oath`。
3. **Mac の画面を、新しい核につなぎ替える**（`Engine` の中身を差し替える）。
4. **iOS・Android・Windows・Electron に、広げる。**
5. 古い方式（ブラウザ部品）の版は、移行が終わるまで、保守として残す。

## 守ること

- 公開サイトに、**部屋を作る・入る・話す**操作は、利用者の確認なしでやらない。確認は、リョータの部屋・テスト用の部屋で行う。
- **Origin を名乗らない。** 上流の方針（`docs/PROTOCOL.md` §2.3）に従う。
- 受け取ったものは信用しない（長さ・型・制御文字・連打。§7）。知らない action は、黙って無視する（§8）。
- `docs/PROTOCOL.md` は草稿で、基準が v0.15.23。**食い違ったら、実装（`index.html` と Trystero のコード）が正しい。**

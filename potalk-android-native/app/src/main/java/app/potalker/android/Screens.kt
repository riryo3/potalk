package app.potalker.android

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.ui.platform.LocalContext
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import org.json.JSONArray
import org.json.JSONObject

/** 見た目（昼夜）。元のサイトの 4 択（時刻で変わる・端末に合わせる・ずっと昼・ずっと夜）と同じ */
object Look {
    var mode by mutableStateOf("time")
    var systemDark by mutableStateOf(true)
    var minute by mutableStateOf(0)   // 時刻モードのとき、1 分ごとに更新して、昼夜の切り替わりを拾う
    val dark: Boolean get() = when (mode) {
        "night" -> true
        "day" -> false
        "auto" -> systemDark
        else -> minute < 6 * 60 + 15 || minute >= 18 * 60 + 15   // 夜明け 6:00 ごろ・日没 18:15（サイトと同じ）
    }
}
val Bg get() = if (Look.dark) Color(0xFF0F1426) else Color(0xFFF3EFE8)
val Card get() = if (Look.dark) Color(0xFF1B2340) else Color(0xFFE6DFD3)
val Teal get() = if (Look.dark) Color(0xFF16B8A6) else Color(0xFF00796B)
val Red = Color(0xFFD93036)
val Orange = Color(0xFFD9822B)
val Dim get() = if (Look.dark) Color(0xFF9AA0B5) else Color(0xFF5E766D)
val Ink get() = if (Look.dark) Color.White else Color(0xFF1E3A33)   // 文字

/** いま、前に出している窓（ひとこと・部屋一覧・設定） */
enum class Panel { None, Chat, Mail, Lobby, Settings }
var panel by mutableStateOf(Panel.None)

fun JSONObject.arr(k: String): List<JSONObject> { val a = optJSONArray(k) ?: JSONArray(); return List(a.length()) { a.getJSONObject(it) } }

@Composable
fun LobbyScreen() {
    val me = Engine.profile
    var menu by remember { mutableStateOf(false) }
    var create by remember { mutableStateOf(false) }
    var query by remember { mutableStateOf("") }
    var joinPick by remember { mutableStateOf<String?>(null) }
    LazyColumn(Modifier.fillMaxSize().padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        item {
            Spacer(Modifier.height(8.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("ぽっと通話", Modifier.weight(1f), fontSize = 22.sp, fontWeight = FontWeight.Bold, color = Ink)
                Text("非公式・Android", fontSize = 11.sp, color = Dim)
            }
        }
        // 自分の名前（押すと、名前・アイコン、名刺、自衛ワードの入口が出る）
        item {
            Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(Card).clickable { menu = true }.padding(horizontal = 12.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(me?.optString("emoji").orEmpty().ifEmpty { "🙂" }, fontSize = 24.sp)
                Spacer(Modifier.padding(5.dp))
                Text(me?.optString("name").orEmpty().ifEmpty { "…" }, Modifier.weight(1f), fontSize = 16.sp, fontWeight = FontWeight.Bold, color = Ink, maxLines = 1)
                Text("設定 ▾", color = Dim, fontSize = 13.sp)
            }
        }
        // 部屋を作るボタン（1 行）
        item { Button({ create = true }, Modifier.fillMaxWidth(), colors = ButtonDefaults.buttonColors(containerColor = Teal, contentColor = Color.White)) { Text("＋ 部屋を作る") } }
        // 検索（1 行）と、その右に、一覧の再読み込み
        item {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(query, { query = it.take(200) }, Modifier.weight(1f), placeholder = { Text("🔍 部屋名・話題・人の名前・URL", maxLines = 1) }, singleLine = true,
                    trailingIcon = { if (query.isNotEmpty()) Text("✕", Modifier.clickable { query = "" }.padding(12.dp), color = Dim) })
                Box(Modifier.size(56.dp).clip(RoundedCornerShape(14.dp)).background(Card).clickable { Engine.cmd("type" to "refreshLobby") }, contentAlignment = Alignment.Center) { Text("🔄", fontSize = 22.sp) }
            }
        }
        item { Text("通話中の部屋", fontSize = 15.sp, fontWeight = FontWeight.Bold, color = Ink) }
        roomsList(this, query = query) { id -> joinPick = id }
        item { Spacer(Modifier.height(24.dp)) }
    }
    if (menu) ProfileMenu { menu = false }
    if (create) CreateRoomDialog { create = false }
    joinPick?.let { id ->
        val r = Engine.lobby?.arr("rooms").orEmpty().firstOrNull { it.optString("id") == id }
        val title = r?.optString("sub")?.ifEmpty { null } ?: r?.optString("name").orEmpty().ifEmpty { "この部屋" }
        androidx.compose.material3.AlertDialog(
            onDismissRequest = { joinPick = null }, containerColor = Card,
            title = { Text("部屋に入りますか？", color = Ink) },
            text = { Text("「$title」に入ります。", color = Ink) },
            confirmButton = { androidx.compose.material3.TextButton({ joinPick = null; Engine.joinRoom(id) }) { Text("入る", color = Teal) } },
            dismissButton = { androidx.compose.material3.TextButton({ joinPick = null }) { Text("やめる", color = Dim) } }
        )
    }
}

/** 自分の名前を押したときの入口 */
@Composable
private fun ProfileMenu(close: () -> Unit) {
    val ctx = LocalContext.current
    androidx.compose.material3.AlertDialog(
        onDismissRequest = close, containerColor = Card,
        title = { Text("設定", color = Ink) },
        text = {
            Column {
                for ((label, act) in listOf<Pair<String, () -> Unit>>(
                    "👤 名前・アイコン" to { page = Page.Profile },
                    "📇 名刺（画像・SNS・本人確認）" to { Engine.cmd("type" to "cardEdit") },
                    "🛡 自衛ワード" to { page = Page.Banned },
                    "🔄 更新を確認（いまの版 ${Updater.current(ctx)}）" to { Updater.check(ctx, true) },
                )) Text(label, Modifier.fillMaxWidth().clickable { close(); act() }.padding(vertical = 14.dp), color = Ink, fontSize = 16.sp)
                Spacer(Modifier.height(6.dp))
                MuteSettings()
            }
        },
        confirmButton = { androidx.compose.material3.TextButton(close) { Text("閉じる", color = Teal) } }
    )
}

/** 部屋を作る：部屋の名前と、雑談・配信を決める */
@Composable
private fun CreateRoomDialog(close: () -> Unit) {
    var name by remember { mutableStateOf("") }
    var broadcast by remember { mutableStateOf(false) }
    androidx.compose.material3.AlertDialog(
        onDismissRequest = close, containerColor = Card,
        title = { Text("部屋を作る", color = Ink) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(name, { name = it.take(30) }, Modifier.fillMaxWidth(), placeholder = { Text("部屋の名前（○○の部屋）") }, singleLine = true)
                for ((label, bc) in listOf("🏠 雑談（みんなで話す）" to false, "📣 配信（あなたの声だけ）" to true))
                    Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(if (broadcast == bc) Teal.copy(alpha = 0.35f) else Bg).clickable { broadcast = bc }.padding(horizontal = 12.dp, vertical = 12.dp)) {
                        Text(label, color = Ink, fontSize = 15.sp, fontWeight = if (broadcast == bc) FontWeight.Bold else FontWeight.Normal)
                    }
            }
        },
        confirmButton = {
            androidx.compose.material3.TextButton({
                if (name.isNotBlank()) { Engine.createRoom(name.trim(), broadcast); close() }
            }, enabled = name.isNotBlank()) { Text("作る", color = Teal) }
        },
        dismissButton = { androidx.compose.material3.TextButton(close) { Text("やめる", color = Dim) } }
    )
}

/** 検索：部屋名・話題タグ・いまいる人の名前を探す。全角半角・大文字小文字・ひらがなカタカナを区別しない。部屋の URL（#room=…）を貼ると、その部屋に絞り込む */
private fun roomMatches(r: JSONObject, q: String): Boolean {
    val t = q.trim(); if (t.isEmpty()) return true
    val m = Regex("room=([^&\\s]+)").find(t)
    if (m != null) return r.optString("id") == m.groupValues[1]
    val key = Engine.fold(t)
    val texts = mutableListOf(r.optString("name"), r.optString("sub"), r.optString("subBy"))
    r.optJSONArray("people")?.let { a -> for (i in 0 until a.length()) texts += a.getJSONObject(i).optString("name") }
    return texts.any { Engine.fold(it).contains(key) }
}

/** 通話中の部屋の一覧（ロビーの画面と、部屋の中の「部屋一覧」で、同じものを使う） */
fun roomsList(scope: androidx.compose.foundation.lazy.LazyListScope, exceptId: String = "", query: String = "", onPick: (String) -> Unit) {
    val all = Engine.lobby?.arr("rooms").orEmpty().filter { (exceptId.isEmpty() || it.optString("id") != exceptId) && !Engine.isBannedRoom(it) }
    val rooms = all.filter { roomMatches(it, query) }
    if (rooms.isEmpty()) scope.item { Text(if (all.isNotEmpty()) "「${query.trim()}」に合う部屋は、ありません" else Engine.lobby?.optString("status").orEmpty().ifEmpty { "部屋を探しています…" }, color = Dim) }
    scope.items(rooms) { r ->
        val ctx = LocalContext.current
        val ptt = r.optString("ptt")   // 🔘 ぽちっと通話の部屋：ほかのページ（/ptt/）への入り口。ブラウザで開く
        Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(Card).clickable {
            if (ptt.isNotEmpty()) runCatching { ctx.startActivity(android.content.Intent(android.content.Intent.ACTION_VIEW, android.net.Uri.parse("https://potalk.app/ptt/?r=$ptt"))) }
            else onPick(r.optString("id"))
        }.padding(14.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text((if (ptt.isNotEmpty()) r.optString("name") else r.optString("sub").ifEmpty { r.optString("name") }).ifEmpty { "（名前なし）" }, Modifier.weight(1f), fontWeight = FontWeight.Bold, color = Ink, maxLines = 1)
                Text(r.optString("count"), color = Teal, fontWeight = FontWeight.Bold)
                // 入る前に、部屋の名前とリンクをコピーする（ウェブ版の共有ボタンと同じ：「🫖 部屋名 - 名前」＋改行＋URL）
                if (ptt.isEmpty()) Text("🔗", Modifier.padding(start = 6.dp).clip(CircleShape).clickable {
                    val who = r.arr("people").map { it.optString("name").trim() }.filter { it.isNotEmpty() }.distinct().joinToString("、")
                    val nm = r.optString("sub").ifEmpty { r.optString("name") }.ifEmpty { "部屋" }
                    val text = (if (r.optBoolean("bc")) "📣 " else "🫖 ") + nm + " - " + who.ifEmpty { "ゲスト" } + "\nhttps://potalk.app/#room=" + r.optString("id")
                    (ctx.getSystemService(android.content.Context.CLIPBOARD_SERVICE) as android.content.ClipboardManager).setPrimaryClip(android.content.ClipData.newPlainText("potalk", text))
                    android.widget.Toast.makeText(ctx, "部屋名とリンクをコピーしました", android.widget.Toast.LENGTH_SHORT).show()
                }.padding(6.dp), fontSize = 16.sp)
            }
            if (r.optString("sub").isNotEmpty()) Text(if (ptt.isNotEmpty()) r.optString("sub") else r.optString("name"), color = Dim, fontSize = 13.sp, maxLines = if (ptt.isNotEmpty()) 2 else 1)
            // 経過時間と、その部屋の声の大きさ（点字の波。ページが描く文字列をそのまま出す）
            val dur = r.optString("dur"); val eq = r.optString("eq")
            if (dur.isNotEmpty() || eq.isNotBlank()) Row(verticalAlignment = Alignment.CenterVertically) {
                Text(dur, Modifier.weight(1f), color = Dim, fontSize = 12.sp, maxLines = 1)
                if (eq.isNotBlank()) Text(eq, Modifier.padding(end = 6.dp), color = Teal, fontSize = 12.sp, maxLines = 1) // 🔗 の見える右端に揃える
            }
            val ps = r.arr("people").joinToString("  ") { it.optString("em") + it.optString("name") + (if (it.optBoolean("muted")) "🔇" else "") }
            if (ps.isNotEmpty()) Text(ps, color = Ink, fontSize = 13.sp, maxLines = 1)
        }
    }
}

@Composable
fun RoomScreen() {
    val room = Engine.room ?: return
    BackHandler(enabled = panel != Panel.None) { panel = Panel.None }
    LaunchedEffectChat()
    Column(Modifier.fillMaxSize()) {
        // 内容の部分（下のタブは、いつも見えるように、この外に置く）
        Box(Modifier.weight(1f).fillMaxWidth()) {
            RoomMain(room, Modifier.fillMaxSize())
            // 浮かぶリアクション（触れない）
            FlyingReactions()
            ChatBubbles()
            // 画面の右端のタブ：押す／左へスワイプで、ひとこと欄が出る
            EdgeTab(Modifier.align(Alignment.CenterEnd), room.optBoolean("bcast"))
            when (panel) {
                Panel.Chat -> ChatDrawer()
                Panel.Mail -> MailDrawer(room)
                Panel.Lobby -> LobbySheet(room)
                Panel.Settings -> SettingsSheet(room)
                Panel.None -> {}
            }
        }
        BottomTabs()
    }
    CardDialog(room)
    IgnoreDialog(room)
}

@Composable
private fun LaunchedEffectChat() {
    androidx.compose.runtime.LaunchedEffect(panel) {
        Engine.chatOpen = panel == Panel.Chat
        if (panel == Panel.Chat) Engine.unread = 0
    }
}

@Composable
private fun RoomMain(room: JSONObject, modifier: Modifier) {
    Column(modifier.padding(horizontal = 16.dp)) {
        Spacer(Modifier.height(12.dp))
        var renaming by remember { mutableStateOf(false) }
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(room.optString("state").ifEmpty { "通話中" }, Modifier.weight(1f, fill = false), fontSize = 15.sp, fontWeight = FontWeight.Bold, color = Ink)
            if (room.optBoolean("renameCan")) Text("✏️", Modifier.padding(start = 6.dp).clip(CircleShape).clickable { renaming = true }.padding(6.dp), fontSize = 16.sp)
        }
        if (renaming) RenameDialog(room.optString("renameName")) { renaming = false; it?.takeIf { t -> t.isNotEmpty() }?.let { t -> Engine.cmd("type" to "rename", "text" to t) } }
        val tag = room.optJSONObject("tag")
        if (tag != null && tag.optBoolean("show")) {
            var edit by remember { mutableStateOf(false) }
            Row(verticalAlignment = Alignment.CenterVertically) {
                LinkText("🏷 " + tag.optString("text").ifEmpty { "話題はまだありません" }, Dim, 13.sp, Modifier.weight(1f))
                androidx.compose.material3.TextButton({ edit = true }) { Text(tag.optString("btn").ifEmpty { "つける" }, color = Teal) }
            }
            if (edit) TagDialog("") { edit = false; it?.let { t -> Engine.cmd("type" to "tag", "text" to t) } }
        }
        // 配信部屋で、いま届いているおたより
        room.optJSONObject("mailNow")?.let { m ->
            Column(Modifier.fillMaxWidth().padding(top = 6.dp).clip(RoundedCornerShape(10.dp)).background(Color(0xFF12524C)).clickable { panel = Panel.Mail }.padding(10.dp)) {
                Text(m.optString("cap"), color = Dim, fontSize = 11.sp)
                LinkText(m.optString("who") + " " + m.optString("text"), Color.White, 14.sp)
            }
        }
        // ページが出すお知らせ・警告（マイクが使えなかった／音が届いていない など）
        for (msg in listOf(room.optString("notice"), room.optString("audioWarn"), room.optString("crowdNote"))) if (msg.isNotEmpty()) {
            Spacer(Modifier.height(6.dp))
            Text(msg, Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp)).background(if (msg.startsWith("🔌") || msg.contains("失敗") || msg.contains("できません") || msg.contains("に達しました")) Red else Orange).padding(10.dp), color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.Bold)
        }
        Spacer(Modifier.height(8.dp))
        val members = room.arr("members")
        Text("いま一緒にいる人：${members.size}人", color = Dim, fontSize = 13.sp)
        Spacer(Modifier.height(6.dp))
        LazyColumn(Modifier.weight(1f).padding(end = 26.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {      // 右端のタブが、♥ などに重ならないように、右を空ける
            itemsIndexed(members) { idx, m ->
                val speaking = m.optBoolean("speaking")
                Row(Modifier.fillMaxWidth().onGloballyPositioned { rowBounds[if (m.optBoolean("you")) "\u0000you" else "n:" + m.optString("name")] = it.boundsInRoot() }.clip(RoundedCornerShape(12.dp)).background(if (speaking) Teal.copy(alpha = 0.25f) else Card)
                    .clickable(enabled = m.optBoolean("tap")) { Engine.cmd("type" to "card", "i" to idx) }.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(m.optString("em"), fontSize = 24.sp)
                    Spacer(Modifier.padding(6.dp))
                    Column(Modifier.weight(1f)) {
                        Text((m.optString("mark").let { if (it.isEmpty()) "" else "$it " }) + m.optString("name") + if (m.optBoolean("you")) "（あなた）" else "", color = Ink, fontWeight = FontWeight.Bold, maxLines = 1)
                        if (m.optString("stage").isNotEmpty()) Text(m.optString("stage"), color = Teal, fontSize = 12.sp)
                    }
                    if (m.optBoolean("muted")) Text("🔇", fontSize = 18.sp)
                    m.optJSONObject("grant")?.let { g -> Text(if (g.optBoolean("on")) "登壇中" else "登壇", Modifier.padding(start = 6.dp).clip(RoundedCornerShape(8.dp)).background(if (g.optBoolean("on")) Teal else Card).clickable { Engine.cmd("type" to "grant", "i" to idx) }.padding(horizontal = 8.dp, vertical = 4.dp), color = if (g.optBoolean("on")) Color.White else Ink, fontSize = 12.sp) }
                    m.optJSONObject("ig")?.let { ig -> Text(if (ig.optBoolean("off")) "♡" else "♥", Modifier.padding(start = 8.dp).clickable { Engine.cmd("type" to "ignoreRow", "i" to idx) }, color = Red, fontSize = 20.sp) }
                }
            }
            // 入室しているけれど、自分とつながっていない人（雑談部屋だけ）
            val un = unconnectedNames(room)
            if (un.isNotEmpty()) item {
                Column(Modifier.fillMaxWidth().padding(vertical = 6.dp)) {
                    Text("入室しているけれど、つながっていない人（${un.size}人）", color = Dim, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    Text(un.joinToString("、"), color = Dim, fontSize = 13.sp)
                    Text("入ったばかりの人は、数秒でつながります。ずっと出るときは、「つなぎ直す」を試してください。", color = Dim.copy(alpha = 0.7f), fontSize = 11.sp)
                }
            }
        }
        // リアクション
        val reactions = room.optJSONArray("reactions")
        if (reactions != null && reactions.length() > 0) {
            Row(Modifier.fillMaxWidth().padding(top = 8.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                for (i in 0 until reactions.length()) {
                    Box(Modifier.size(38.dp).clip(RoundedCornerShape(10.dp)).background(Card).clickable { Engine.cmd("type" to "react", "i" to i) }, contentAlignment = Alignment.Center) {
                        Text(reactions.optString(i), fontSize = 20.sp)
                    }
                }
            }
        }
        val muted = room.optBoolean("muted")
        val speak = room.optJSONObject("speak"); val raise = room.optJSONObject("raise")
        if ((speak != null && speak.optBoolean("show")) || (raise != null && raise.optBoolean("show"))) {
            Row(Modifier.fillMaxWidth().padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (speak != null && speak.optBoolean("show")) Button({ Engine.cmd("type" to "speak") }, Modifier.weight(1f), enabled = !speak.optBoolean("disabled"), colors = ButtonDefaults.buttonColors(containerColor = Teal, contentColor = Color.White)) { Text(speak.optString("label")) }
                if (raise != null && raise.optBoolean("show")) Button({ Engine.cmd("type" to "raise") }, Modifier.weight(1f), colors = ButtonDefaults.buttonColors(containerColor = Card, contentColor = Ink)) { Text(raise.optString("label")) }
            }
        }
        Row(Modifier.fillMaxWidth().padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button({ Engine.cmd("type" to "mute") }, Modifier.weight(1f), colors = ButtonDefaults.buttonColors(containerColor = if (muted) Orange else Card, contentColor = if (muted) Color.White else Ink)) { Text(if (muted) "🎤 ミュート中" else "🎤 ミュート") }
            Button({ Engine.toggleSpeaker() }, Modifier.weight(1f), colors = ButtonDefaults.buttonColors(containerColor = if (Engine.spkMuted) Orange else Card, contentColor = if (Engine.spkMuted) Color.White else Ink)) { Text(if (Engine.spkMuted) "🔇 ミュート中" else "🔈 ミュート") }
        }
        val ctx = LocalContext.current
        Row(Modifier.fillMaxWidth().padding(top = 6.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button({
                val url = room.optString("share")
                if (url.isNotEmpty()) {
                    (ctx.getSystemService(android.content.Context.CLIPBOARD_SERVICE) as android.content.ClipboardManager).setPrimaryClip(android.content.ClipData.newPlainText("potalk", url))
                    android.widget.Toast.makeText(ctx, "リンクをコピーしました", android.widget.Toast.LENGTH_SHORT).show()
                }
            }, Modifier.weight(1f), colors = ButtonDefaults.buttonColors(containerColor = Card, contentColor = Ink)) { Text("🔗 リンクの取得") }
            Button({ Engine.cmd("type" to "reconnect") }, Modifier.weight(1f), colors = ButtonDefaults.buttonColors(containerColor = Card, contentColor = Ink)) { Text("🔄 つなぎ直す") }
        }
        var leaveAsk by remember { mutableStateOf(false) }
        Button({ leaveAsk = true }, Modifier.fillMaxWidth().padding(top = 6.dp, bottom = 8.dp), colors = ButtonDefaults.buttonColors(containerColor = Red, contentColor = Color.White)) { Text("退出") }
        if (leaveAsk) androidx.compose.material3.AlertDialog(
            onDismissRequest = { leaveAsk = false }, containerColor = Card,
            title = { Text("退出しますか？", color = Ink) },
            text = { Text("この部屋から出て、ロビーに戻ります。", color = Ink) },
            confirmButton = { androidx.compose.material3.TextButton({ leaveAsk = false; Engine.cmd("type" to "leave") }) { Text("退出する", color = Red) } },
            dismissButton = { androidx.compose.material3.TextButton({ leaveAsk = false }) { Text("やめる", color = Dim) } }
        )
    }
}

/** 部屋の画面の、参加者の行の場所（リアクションの絵文字が、押した人の行から出るために使う） */
val rowBounds = androidx.compose.runtime.mutableStateMapOf<String, androidx.compose.ui.geometry.Rect>()

/** 誰かがリアクションを押すと、その人の行から、絵文字が浮かんで、消える（Mac 版と同じ：行の左から 36 のあたりに出て、1.4 秒で 90 上がって、少し大きくなりながら、薄くなる） */
@Composable
private fun FlyingReactions() {
    var origin by remember { mutableStateOf(androidx.compose.ui.geometry.Offset.Zero) }
    val density = androidx.compose.ui.platform.LocalDensity.current
    Box(Modifier.fillMaxSize().onGloballyPositioned { origin = it.positionInRoot() }) {
        for (f in Engine.flies.toList()) androidx.compose.runtime.key(f.id) {
            val t = remember { androidx.compose.animation.core.Animatable(0f) }
            androidx.compose.runtime.LaunchedEffect(Unit) {
                t.animateTo(1f, androidx.compose.animation.core.tween(1400, easing = androidx.compose.animation.core.LinearOutSlowInEasing))
                Engine.flies.remove(f)
            }
            val r = rowBounds[if (f.self) "\u0000you" else "n:" + f.who]
            val x = with(density) { ((r?.left ?: (origin.x + 40.dp.toPx())) - origin.x).toDp() } + 36.dp + f.dx.dp - 15.dp
            val y = with(density) { ((r?.center?.y ?: (origin.y + 200.dp.toPx())) - origin.y).toDp() } - 17.dp
            Text(
                f.emoji, fontSize = 26.sp,
                modifier = Modifier.offset(x, y - 90.dp * t.value).graphicsLayer { alpha = 1f - t.value; val sc = 0.6f + 0.4f * t.value; scaleX = sc; scaleY = sc }
            )
        }
    }
}

/** ロビーの在室には出ているが、部屋のメンバー（自分とつながっている人）にいない人の名前。雑談部屋だけ（配信部屋の聞き役は、名前を送らないので、分からない） */
private fun unconnectedNames(room: JSONObject): List<String> {
    if (!room.optBoolean("joined") || room.optBoolean("bcast")) return emptyList()
    val rid = room.optString("rid"); if (rid.isEmpty()) return emptyList()
    val lr = Engine.lobby?.arr("rooms").orEmpty().firstOrNull { it.optString("id") == rid } ?: return emptyList()
    fun key(t: String) = Engine.fold(t.filter { !it.isWhitespace() })
    val have = HashMap<String, Int>()
    for (m in room.arr("members")) { val k = key(m.optString("name") + m.optString("stage")); have[k] = (have[k] ?: 0) + 1 }   // 自分も含める（ロビーには、自分の分も出る）
    val out = ArrayList<String>()
    for (p in lr.arr("people")) {
        val k = key(p.optString("name"))
        val n = have[k] ?: 0
        if (n > 0) have[k] = n - 1 else out.add(p.optString("em") + p.optString("name").trim())
    }
    return out
}

/** ひとこと（チャット）の吹き出し：書いた人の行の上に、ポワンと出て、少し上がりながら、薄くなって消える（ぽっと通話のページと同じ） */
@Composable
private fun ChatBubbles() {
    var origin by remember { mutableStateOf(androidx.compose.ui.geometry.Offset.Zero) }
    val density = androidx.compose.ui.platform.LocalDensity.current
    Box(Modifier.fillMaxSize().onGloballyPositioned { origin = it.positionInRoot() }) {
        for (b in Engine.bubbles.toList()) androidx.compose.runtime.key(b.id) {
            val t = remember { androidx.compose.animation.core.Animatable(0f) }
            androidx.compose.runtime.LaunchedEffect(Unit) {
                t.animateTo(1f, androidx.compose.animation.core.tween(4600, easing = androidx.compose.animation.core.LinearEasing))
                Engine.bubbles.remove(b)
            }
            val r = rowBounds[if (b.self) "\u0000you" else "n:" + b.who]
            if (r != null) {
                val x = with(density) { (r.left - origin.x).toDp() } + 44.dp
                val y = with(density) { (r.top - origin.y).toDp() } - 30.dp
                val v = t.value
                val pop = if (v < 0.06f) v / 0.06f else 1f            // 出る：0〜6%
                val fade = if (v > 0.82f) 1f - (v - 0.82f) / 0.18f else 1f   // 消える：82〜100%
                Text(
                    b.text, color = Ink, fontSize = 13.sp, maxLines = 3,
                    modifier = Modifier.offset(x, y.coerceAtLeast(2.dp) - (14.dp * (if (v > 0.82f) (v - 0.82f) / 0.18f else 0f)))
                        .widthIn(max = 260.dp)
                        .graphicsLayer { alpha = pop * fade; val sc = 0.85f + 0.15f * pop; scaleX = sc; scaleY = sc; transformOrigin = androidx.compose.ui.graphics.TransformOrigin(0f, 1f) }
                        .clip(RoundedCornerShape(12.dp)).background(Card).padding(horizontal = 10.dp, vertical = 7.dp)
                )
            }
        }
    }
}

/** 画面の下のタブ：部屋 ／ 部屋一覧 ／ 設定 */
@Composable
private fun BottomTabs() {
    Row(Modifier.fillMaxWidth().background(Card).navigationBarsPadding().height(56.dp)) {
        @Composable fun tab(label: String, p: Panel, mod: Modifier) {
            val on = panel == p
            Column(mod.fillMaxSize().clickable { panel = p }, horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
                Text(label, color = if (on) Teal else Dim, fontWeight = if (on) FontWeight.Bold else FontWeight.Normal, fontSize = 13.sp)
                if (on) Box(Modifier.padding(top = 3.dp).width(28.dp).height(3.dp).clip(RoundedCornerShape(2.dp)).background(Teal))
            }
        }
        tab("👥 部屋", Panel.None, Modifier.weight(1f))
        tab("🏠 部屋一覧", Panel.Lobby, Modifier.weight(1f))
        tab("⚙ 設定", Panel.Settings, Modifier.weight(1f))
    }
}

/** 画面の右端のタブ（💬 ひとこと、配信部屋では 📮 おたよりも）。新着があると、赤い数が付く */
@Composable
private fun EdgeTab(modifier: Modifier, bcast: Boolean) {
    Column(modifier, verticalArrangement = Arrangement.spacedBy(10.dp)) {
        @Composable fun tab(emoji: String, p: Panel, badge: Int) {
            Box(
                Modifier.width(34.dp).height(84.dp)
                    .clip(RoundedCornerShape(topStart = 14.dp, bottomStart = 14.dp))
                    .background(Teal)
                    .clickable { panel = p }
                    .pointerInput(Unit) { detectHorizontalDragGestures { _, dx -> if (dx < -6) panel = p } },
                contentAlignment = Alignment.Center
            ) {
                Text(emoji, fontSize = 20.sp)
                if (badge > 0) Box(Modifier.align(Alignment.TopStart).padding(3.dp).size(18.dp).clip(CircleShape).background(Red), contentAlignment = Alignment.Center) {
                    Text(if (badge > 9) "9+" else "$badge", color = Color.White, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                }
            }
        }
        tab("💬", Panel.Chat, Engine.unread)
        if (bcast) tab("📮", Panel.Mail, 0)
    }
}

#!/usr/bin/env python3
"""
ぽっと通話（potalk.app）の最新のページを取ってきて、Potalker が頼りにしている目印が、全部あるかを確かめる。
  1. bridge の読み取りが使う、要素の ID と、クラス
  2. ページに差し込む処理（PagePatcher）が探す、決まった文字列（1 つだけ見つかる必要がある）
欠けたものがあれば、一覧を出して、終了コード 1 で終わる（GitHub Actions が失敗して、知らせが届く）。

使い方:  python3 tools/check_upstream.py [HTML のファイルまたは URL]
         （省略すると、https://potalk.app/ を取る）
"""
import re, sys, pathlib, urllib.request

ROOT = pathlib.Path(__file__).resolve().parent.parent
URL = 'https://potalk.app/'

# 古いページ用の「予備」として読むだけの目印。無くなっていても、失敗にしない
OPTIONAL_IDS = {'peerNotice', 'audioWarn', 'crowdNote', 'share'}
# 上流が、もう出さなくなった（無くても、アプリは困らない）クラス。名刺の下の説明文は、v0.16 の途中で無くなった
OPTIONAL_CLASSES = {'cd-foot-note'}

def fetch(src):
    if src.startswith('http'):
        req = urllib.request.Request(src, headers={'User-Agent': 'Potalker-upstream-check'})
        return urllib.request.urlopen(req, timeout=60).read().decode('utf-8')
    return pathlib.Path(src).read_text(encoding='utf-8')

def bridge_selectors():
    js = (ROOT / 'bridge/bridge.template.js').read_text(encoding='utf-8') + (ROOT / 'bridge/extra.android.js').read_text(encoding='utf-8')
    ids = set(re.findall(r"\$\('([A-Za-z][A-Za-z0-9_]*)'\)", js))
    classes = set()
    # セレクタとして渡している文字列だけを見る（'.room-name'、'#members .member'、'.m-emoji.m-tap' など）
    for lit in re.findall(r"'([^'\n]{2,80})'", js):
        if not re.fullmatch(r"[#.\w\s>\[\]=:\-,()*\"']+", lit): continue
        if not re.search(r"[#.][A-Za-z]", lit): continue
        if re.search(r"\.(com|js|jpg|png)\b", lit): continue
        for m in re.finditer(r"#([A-Za-z][\w-]*)", lit): ids.add(m.group(1))
        for m in re.finditer(r"\.([A-Za-z][\w-]*)", lit): classes.add(m.group(1))
    return ids, classes

def patcher_anchors():
    src = (ROOT / 'potalk-swift/Sources/PotalkMac/PagePatcher.swift').read_text(encoding='utf-8')
    out = []
    for m in re.finditer(r'Patch\(find: "((?:[^"\\]|\\.)*)"', src):
        s = m.group(1).replace('\\n', '\n').replace('\\"', '"').replace('\\\\', '\\')
        out.append(s)
    return out

def main():
    html = fetch(sys.argv[1] if len(sys.argv) > 1 else URL)
    ver = re.search(r'ぽっと通話〈実験版〉 (v[0-9.]+)', html)
    print('ページの版：', ver.group(1) if ver else '（見つかりません）', ' 大きさ：', len(html))
    ids, classes = bridge_selectors()
    missing = []
    for i in sorted(ids):
        # 静的な HTML の id="…"、または、JS で作る要素の .id = '…'。（JS の中で $('…') と呼んでいるだけでは、あることにならない）
        found = ('id="%s"' % i in html) or ("id = '%s'" % i in html) or ("id='%s'" % i in html)
        if not found and i not in OPTIONAL_IDS: missing.append('要素の ID：#' + i)
    for c in sorted(classes):
        if c not in html and c not in OPTIONAL_CLASSES: missing.append('クラス：.' + c)
    for a in patcher_anchors():
        n = html.count(a)
        if n != 1: missing.append('差し込みの目印（%d 件見つかった。1 件のはず）：%s' % (n, a[:60].replace('\n', '⏎')))
    print('確かめた：ID %d 個・クラス %d 個・差し込みの目印 %d 個' % (len(ids), len(classes), len(patcher_anchors())))
    if missing:
        print('\n❌ 見つからないもの：')
        for m in missing: print('  -', m)
        print('\n→ ぽっと通話のページの作りが変わった可能性があります。bridge/bridge.template.js と、各版の PagePatcher を見直してください。')
        sys.exit(1)
    print('✅ 全部あります')

main()

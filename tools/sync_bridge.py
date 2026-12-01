#!/usr/bin/env python3
"""
5 つのクライアントが使う「ページの読み取り」の JS（bridge.js）を、元の 1 つ（bridge/bridge.template.js）から、各版へ配る。

使い方:
  python3 tools/sync_bridge.py          元から、各版のファイルを作り直す
  python3 tools/sync_bridge.py --check  各版のファイルが、元から作ったものと同じかを確かめる（違えば、終了コード 1）

bridge/bridge.template.js の中の目印:
  //@@POST@@   アプリへ知らせる 1 行（OS ごとに違う）
  //@@EXTRA@@  Android だけの追加（bridge/extra.android.js。接続の見張り）
直すときは、各版のファイルではなく、bridge/ の中を直す。
"""
import sys, re, pathlib

ROOT = pathlib.Path(__file__).resolve().parent.parent
TPL = (ROOT / 'bridge/bridge.template.js').read_text(encoding='utf-8')
EXTRA = (ROOT / 'bridge/extra.android.js').read_text(encoding='utf-8')

POST = {
    'win':     "const post = (t, d) => { try { window.chrome.webview.postMessage({ t: t, d: d === undefined ? null : d }); } catch (e) {} };",
    'android': "const post = (t, d) => { try { window.PotalkAndroid.post(JSON.stringify({ t: t, d: d === undefined ? null : d })); } catch (e) {} };",
    'electron': "const post = (t, d) => { try { window.__pmPost && window.__pmPost({ t: t, d: d === undefined ? null : d }); } catch (e) {} };",
    'linux':   "const post = (t, d) => { try { window.__pmPost && window.__pmPost({ t: t, d: d === undefined ? null : d }); } catch (e) {} };",
    'swift':   "const post = (t, d) => { try { window.webkit.messageHandlers.pm.postMessage({ t: t, d: d === undefined ? null : d }); } catch (e) {} };",
}

def build(kind):
    out = []
    for line in TPL.split('\n'):
        s = line.strip()
        if s == '//@@POST@@':
            out.append(line.replace('//@@POST@@', POST[kind]))
        elif s == '//@@EXTRA@@':
            if kind == 'android':
                out.extend(EXTRA.split('\n'))
        else:
            out.append(line)
    return '\n'.join(out)

SWIFT = ROOT / 'potalk-swift/Sources/PotalkMac/BridgeJS.swift'
# iOS 版は、このリポジトリに入っていない（別の人のフォルダ）ので、あるときだけ合わせる
IOS_SWIFT = ROOT / 'potalk-ios/PotalkerIOS/BridgeJS.swift'
SWIFT_RE = re.compile(r'(static let bridge = #"""\n)(.*?)(\n    """#)', re.S)

def swift_body():
    # Swift の生文字列は、閉じの引用符（インデント 4）の分が取り除かれる。JS の各行は、もともと 4 つ字下げしてあるので、そのまま入れる
    return build('swift')

FILES = {
    'win': ROOT / 'potalk-win/Assets/bridge.js',
    'android': ROOT / 'potalk-android-native/app/src/main/assets/bridge.js',
    'electron': ROOT / 'potalk-electron-R-ver/engine/bridge.js',
    'linux': ROOT / 'potalk-linux/potalk_linux/assets/bridge.js',
}

def main():
    check = '--check' in sys.argv
    bad = []
    for k, p in FILES.items():
        want = build(k)
        have = p.read_text(encoding='utf-8')
        if have != want:
            bad.append(str(p.relative_to(ROOT)))
            if not check: p.write_text(want, encoding='utf-8')
    for target in [SWIFT] + ([IOS_SWIFT] if IOS_SWIFT.exists() else []):
        s = target.read_text(encoding='utf-8')
        m = SWIFT_RE.search(s)
        if not m: sys.exit(str(target) + ' に、bridge の場所が見つかりません')
        if m.group(2) != swift_body():
            bad.append(str(target.relative_to(ROOT)))
            if not check: target.write_text(s[:m.start(2)] + swift_body() + s[m.end(2):], encoding='utf-8')
    if check:
        if bad:
            print('元（bridge/）と違うファイルがあります：'); [print('  ', b) for b in bad]
            print('→ python3 tools/sync_bridge.py で、作り直してください'); sys.exit(1)
        print('bridge：5 つとも、元と同じです')
    else:
        print('作り直したファイル：', bad if bad else 'なし（すべて同じ）')

main()

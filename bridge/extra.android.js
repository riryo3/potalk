
      // ---- 接続の見張り：相手との接続（RTCPeerConnection）とマイクの状態を、10 秒ごとに知らせる（切れたままのときに、アプリが自動でつなぎ直す）----
      const pcs = new Set(), mics = [];
      try {
        const RPC = window.RTCPeerConnection;
        if (RPC && !RPC.__pmWatch) {
          const W = function (...a) { const pc = new RPC(...a); pcs.add(pc); return pc; };
          W.prototype = RPC.prototype; Object.setPrototypeOf(W, RPC); W.__pmWatch = true; window.RTCPeerConnection = W;
        }
        const MP = window.MediaDevices && window.MediaDevices.prototype;
        if (MP && !MP.__pmGum) {
          const g = MP.getUserMedia;
          MP.getUserMedia = async function (c) { const st = await g.call(this, c); try { st.getAudioTracks().forEach(t => mics.push(t)); if (mics.length > 8) mics.shift(); } catch (e) {} return st; };
          MP.__pmGum = true;
        }
      } catch (e) {}
      const failedAt = new WeakMap();
      setInterval(() => {
        let n = 0, ok = 0; const st = {}, now = Date.now();
        for (const pc of [...pcs]) {
          const c = pc.connectionState;
          if (c === 'closed') { pcs.delete(pc); continue; }
          n++; if (c === 'connected') ok++;
          st[c] = (st[c] || 0) + 1;
          // 失敗したまま 60 秒たった接続は、閉じて片付ける（溜まり続けて、メモリを食うのを防ぐ）
          if (c === 'failed') { const t = failedAt.get(pc) || now; failedAt.set(pc, t); if (now - t > 60000) { try { pc.close(); } catch (e) {} } }
          else failedAt.delete(pc);
        }
        const t = mics[mics.length - 1];
        const mb = $('mute'), domMuted = !!(mb && mb.classList.contains('muted'));
        post('health', { n: n, ok: ok, st: st, mic: t ? t.readyState + (t.muted ? '/muted' : '') : '', leak: !!(t && domMuted && t.enabled && t.readyState === 'live') });
      }, 10000);
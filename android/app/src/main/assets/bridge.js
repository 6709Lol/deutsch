/* Мост к Android: озвучка (TextToSpeech) и микрофон (SpeechRecognizer) для страницы внутри приложения. */
(function () {
  if (window.__apkBridge || !window.AndroidBridge) return;
  window.__apkBridge = 1;
  var B = window.AndroidBridge;

  /* ---------- озвучка ---------- */
  var cbs = {}, n = 0, listeners = [];
  function SU(t) { this.text = t || ''; this.lang = 'de-DE'; this.rate = 1; this.pitch = 1; this.volume = 1; this.voice = null; this.onend = null; this.onerror = null; this.onstart = null; }
  SU.prototype.addEventListener = function (t, f) { if (t === 'end') this.onend = f; else if (t === 'error') this.onerror = f; };
  var V = [{ lang: 'de-DE', name: 'Android', localService: true, 'default': true, voiceURI: 'android-de' }];
  var syn = {
    speaking: false, pending: false, paused: false, onvoiceschanged: null,
    getVoices: function () { try { return B.ttsReady() ? V : []; } catch (e) { return []; } },
    speak: function (u) {
      var id = 'u' + (++n); cbs[id] = u; syn.speaking = true;
      var lang = (u.voice && u.voice.lang) || u.lang || 'de-DE';
      try { B.speak(String(u.text || ''), String(lang), Number(u.rate) || 1, id); } catch (e) { delete cbs[id]; }
    },
    cancel: function () { cbs = {}; syn.speaking = false; try { B.stop(); } catch (e) {} },
    pause: function () {}, resume: function () {},
    addEventListener: function (t, f) { if (t === 'voiceschanged') listeners.push(f); },
    removeEventListener: function (t, f) { listeners = listeners.filter(function (x) { return x !== f; }); }
  };
  window.__ttsEnd = function (id, err) {
    var u = cbs[id]; delete cbs[id];
    if (!Object.keys(cbs).length) syn.speaking = false;
    if (!u) return;
    try { if (err) { if (u.onerror) u.onerror({ error: err, utterance: u }); } else if (u.onend) u.onend({ utterance: u }); } catch (e) {}
  };
  window.__voices = function () {
    listeners.forEach(function (f) { try { f(); } catch (e) {} });
    if (syn.onvoiceschanged) try { syn.onvoiceschanged(); } catch (e) {}
  };
  try { Object.defineProperty(window, 'speechSynthesis', { value: syn, configurable: true }); } catch (e) { window.speechSynthesis = syn; }
  window.SpeechSynthesisUtterance = SU;

  /* ---------- микрофон ---------- */
  var cur = null;
  function SR() { this.lang = 'de-DE'; this.interimResults = false; this.maxAlternatives = 1; this.continuous = false; this.onresult = null; this.onerror = null; this.onend = null; this.onstart = null; }
  SR.prototype.start = function () { cur = this; B.srStart(String(this.lang || 'de-DE'), !!this.interimResults, (this.maxAlternatives | 0) || 1); };
  SR.prototype.stop = function () { try { B.srStop(); } catch (e) {} };
  SR.prototype.abort = SR.prototype.stop;
  SR.prototype.addEventListener = function (t, f) { this['on' + t] = f; };
  function res(list, fin) { var r = list.map(function (t) { return { transcript: t, confidence: 0 }; }); r.isFinal = fin; return { resultIndex: 0, results: [r] }; }
  window.__srPartial = function (t) { if (cur && cur.onresult && t) try { cur.onresult(res([t], false)); } catch (e) {} };
  window.__srResult = function (arr) { if (cur && cur.onresult && arr && arr.length) try { cur.onresult(res(arr, true)); } catch (e) {} };
  window.__srError = function (e) { if (cur && cur.onerror) try { cur.onerror({ error: e }); } catch (x) {} };
  window.__srEnd = function () { var c = cur; if (c && c.onend) try { c.onend(); } catch (e) {} };
  var ok = false; try { ok = B.srAvailable(); } catch (e) {}
  if (ok) { window.webkitSpeechRecognition = SR; window.SpeechRecognition = SR; }
})();

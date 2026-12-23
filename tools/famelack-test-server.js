// 本地测试页：模拟 famelack.com 频道页里开始播放音频/视频。
// 用法：node tools/famelack-test-server.js
// 在模拟器里把 Famelack 地址设为 http://10.0.2.2:8765/?autoplay=1
// 打开页面后音频自动开始播放；1.1.4 起 App 不应自动全屏，测试应保留标题栏/底部导航并启动电视后台服务。
const http = require('http');

function toneWav(seconds, freq, sampleRate) {
  const samples = seconds * sampleRate;
  const dataSize = samples * 2;
  const buf = Buffer.alloc(44 + dataSize);
  buf.write('RIFF', 0);
  buf.writeUInt32LE(36 + dataSize, 4);
  buf.write('WAVE', 8);
  buf.write('fmt ', 12);
  buf.writeUInt32LE(16, 16);
  buf.writeUInt16LE(1, 20); // PCM
  buf.writeUInt16LE(1, 22); // mono
  buf.writeUInt32LE(sampleRate, 24);
  buf.writeUInt32LE(sampleRate * 2, 28);
  buf.writeUInt16LE(2, 32);
  buf.writeUInt16LE(16, 34);
  buf.write('data', 36);
  buf.writeUInt32LE(dataSize, 40);
  for (let i = 0; i < samples; i++) {
    const value = Math.round(Math.sin((2 * Math.PI * freq * i) / sampleRate) * 8000);
    buf.writeInt16LE(value, 44 + i * 2);
  }
  return buf;
}

const PAGE = `<!doctype html>
<html lang="zh-CN">
<head>
<meta charset="utf-8">
<meta name="viewport" content="width=device-width, initial-scale=1">
<title>CastWave TV Test</title>
<style>
  body { background:#0b0f14; color:#e8edf4; font-family:sans-serif; padding:24px; }
  h1 { font-size:28px; }
  p { font-size:16px; line-height:1.6; color:#9ba9bc; }
  button { font-size:18px; padding:14px 22px; margin:6px 8px 6px 0; border-radius:12px; border:0; background:#ffb454; color:#2a1900; font-weight:700; }
  #player { width:100%; height:160px; margin-top:16px; border-radius:16px; background:#182231; display:flex; align-items:center; justify-content:center; font-size:22px; }
  #player.vjs-playing { background:#0e3b2e; color:#9cf2d2; }
</style>
</head>
<body>
<h1>CastWave TV Test</h1>
<p>这是本地替代页面，用来验证 WebView 播放检测、保活与后台播放。点“Play Channel”开始播放。</p>
<button id="play" onclick="startPlayback()">Play Channel</button>
<button onclick="stopPlayback()">Stop</button>
<div id="player" class="video-js">Player placeholder</div>
<audio id="audio" src="/tone.wav" loop preload="auto"></audio>
<script>
  var audio = document.getElementById('audio');
  function startPlayback() {
    audio.play();
    document.getElementById('player').classList.add('vjs-playing');
  }
  function stopPlayback() {
    audio.pause();
    audio.currentTime = 0;
    document.getElementById('player').classList.remove('vjs-playing');
  }
  if (new URLSearchParams(location.search).get('autoplay') === '1') {
    setTimeout(startPlayback, 2500);
  }
</script>
</body>
</html>`;

// 测试音频保持足够长，便于验证退后台/锁屏后的持续播放。
const wav = toneWav(300, 440, 8000);

// 模拟 famelack.com 手机页的方向引导：
// html.is-phone + 横屏 + 未打开播放器(html.video-open) 时显示 "Turn your phone upright to continue"。
// 播放器打开（video-open）时遮罩消失，横屏可以继续观看。
const GATE_PAGE = `<!doctype html>
<html lang="en">
<head>
<meta charset="utf-8">
<meta name="viewport" content="width=device-width, initial-scale=1">
<title>Famelack Orientation Gate Test</title>
<style>
  html, body { margin:0; height:100%; background:#0b0f14; color:#e8edf4; font-family:sans-serif; }
  #app-content { padding:24px; }
  h1 { font-size:26px; }
  p { font-size:16px; line-height:1.6; color:#9ba9bc; }
  button { font-size:18px; padding:14px 22px; margin:6px 8px 6px 0; border-radius:12px; border:0; background:#ffb454; color:#2a1900; font-weight:700; }
  #player { margin-top:14px; padding:22px; border-radius:16px; background:#182231; font-size:20px; }
  html.video-open #player { background:#0e3b2e; color:#9cf2d2; }
  .rotate-overlay { display:none; }
  @media (orientation: landscape) {
    html.is-phone:not(.video-open) .rotate-overlay {
      display:flex; position:absolute; inset:0; z-index:4000;
      flex-direction:column; align-items:center; justify-content:center; gap:1rem;
      background:#06080c; color:#fff; font-size:1rem; text-align:center;
    }
    html.is-phone:not(.video-open) #app-content { visibility:hidden; }
  }
</style>
</head>
<body>
<div id="app-content">
  <h1>Famelack Navigation Test</h1>
  <p>模拟 famelack.com 手机页：竖屏导航；横屏且未打开播放器时显示方向引导遮罩。</p>
  <button id="play">Play TV channel</button>
  <button id="close">Close player</button>
  <div id="player">Player closed</div>
</div>
<div class="rotate-overlay" role="status" aria-live="polite">
  <svg viewBox="0 0 48 48" width="48" height="48" aria-hidden="true" fill="none" stroke="currentColor" stroke-width="1.5">
    <rect x="17" y="8" width="14" height="24" rx="2.5"></rect>
    <path d="M22 28h4"></path>
    <path d="M9 30a15 15 0 0 0 13 11"></path>
    <path d="M18 37.5l4 3.5-4.5 2.5"></path>
  </svg>
  <p>Turn your phone upright to continue</p>
</div>
<audio id="audio" src="/tone.wav" loop preload="auto"></audio>
<script>
  var root = document.documentElement;
  function isPhone() {
    return navigator.maxTouchPoints !== 0 &&
      /Android.*Mobile/i.test(navigator.userAgent) &&
      Math.min(screen.width, screen.height) < 600;
  }
  function syncPhone() { root.classList.toggle('is-phone', isPhone()); }
  syncPhone();
  window.addEventListener('resize', syncPhone);
  window.matchMedia('(orientation: landscape)').addEventListener('change', syncPhone);
  var playBtn = document.getElementById('play');
  var closeBtn = document.getElementById('close');
  var audio = document.getElementById('audio');
  var player = document.getElementById('player');
  playBtn.addEventListener('click', function() {
    root.classList.add('video-open');
    player.textContent = 'Player open';
    audio.play().catch(function() {});
  });
  closeBtn.addEventListener('click', function() {
    root.classList.remove('video-open');
    player.textContent = 'Player closed';
    audio.pause();
    audio.currentTime = 0;
  });
</script>
</body>
</html>`;

// 测试用 radioinfo 搜索结果：包含结果内重复 URL 和一个无效 URL，Parser 应去重/过滤。
// 模拟器里把 RadioInfo 地址设为 http://10.0.2.2:8765，搜索任何关键词都会返回这几条。
const SEARCH_PAGE = `<!doctype html>
<html lang="en">
<head><meta charset="utf-8"><title>CastWave RadioInfo Search Test</title></head>
<body>
<table>
  <tr class="station-row" data-source-url="https://local.example/jazz-one" data-sort-name="Local Jazz One" data-sort-country="Testland" data-sort-language="english" data-sort-tags="jazz, test"></tr>
  <tr class="station-row" data-source-url="https://LOCAL.example:443/jazz-one" data-sort-name="Duplicate Jazz One" data-sort-country="Testland" data-sort-language="english" data-sort-tags="jazz"></tr>
  <tr class="station-row" data-source-url="https://local.example/jazz-two" data-sort-name="Local Jazz Two" data-sort-country="Testland" data-sort-language="english" data-sort-tags="jazz"></tr>
  <tr class="station-row" data-source-url="http://local.example/jazz-three" data-sort-name="Local Jazz Three" data-sort-country="Testland" data-sort-language="english" data-sort-tags="jazz"></tr>
  <tr class="station-row" data-source-url="ftp://local.example/invalid" data-sort-name="Invalid Stream"></tr>
</table>
</body>
</html>`;

const UA_PAGE = `<!doctype html>
<html lang="en">
<head><meta charset="utf-8"><title>CastWave UA Test</title></head>
<body>
<h1>CastWave UA Test</h1>
<p>navigator.userAgent:</p>
<pre id="ua"></pre>
<script>
  document.getElementById('ua').textContent = navigator.userAgent;
</script>
</body>
</html>`;

const BLANK_PAGE = `<!doctype html>
<html lang="en">
<head><meta charset="utf-8"><title>CastWave Blank Test</title></head>
<body></body>
</html>`;

const CONSOLE_ERROR_PAGE = `<!doctype html>
<html lang="en">
<head><meta charset="utf-8"><title>CastWave Console Error Test</title></head>
<body>
<h1>Console Error Test</h1>
<p>This page emits console warnings/errors for diagnostics verification.</p>
<script>
  console.warn('CastWave test warning', { source: 'test-server' });
  console.error('CastWave test error', new Error('diagnostic-test'));
</script>
</body>
</html>`;

const server = http.createServer((req, res) => {
  if (req.url === '/tone.wav') {
    res.writeHead(200, {
      'Content-Type': 'audio/wav',
      'Content-Length': wav.length,
      'Cache-Control': 'no-store'
    });
    res.end(wav);
    return;
  }
  if (req.url === '/' || req.url.startsWith('/?')) {
    res.writeHead(200, {
      'Content-Type': 'text/html; charset=utf-8',
      'Cache-Control': 'no-store'
    });
    res.end(PAGE);
    return;
  }
  if (req.url === '/portrait-gate' || req.url.startsWith('/portrait-gate?')) {
    res.writeHead(200, {
      'Content-Type': 'text/html; charset=utf-8',
      'Cache-Control': 'no-store'
    });
    res.end(GATE_PAGE);
    return;
  }
  if (req.url === '/search' || req.url.startsWith('/search?')) {
    res.writeHead(200, {
      'Content-Type': 'text/html; charset=utf-8',
      'Cache-Control': 'no-store'
    });
    res.end(SEARCH_PAGE);
    return;
  }
  if (req.url === '/ua' || req.url.startsWith('/ua?')) {
    res.writeHead(200, {
      'Content-Type': 'text/html; charset=utf-8',
      'Cache-Control': 'no-store'
    });
    res.end(UA_PAGE);
    return;
  }
  if (req.url === '/stall' || req.url.startsWith('/stall?')) {
    res.writeHead(200, {
      'Content-Type': 'text/html; charset=utf-8',
      'Cache-Control': 'no-store'
    });
    res.write('<!doctype html><html><body><h1>Stalling page</h1><p>This response never finishes.</p></body>');
    // 故意不调用 res.end()，用于验证 App 的 20 秒加载超时兜底。
    return;
  }
  if (req.url === '/blank' || req.url.startsWith('/blank?')) {
    res.writeHead(200, {
      'Content-Type': 'text/html; charset=utf-8',
      'Cache-Control': 'no-store'
    });
    res.end(BLANK_PAGE);
    return;
  }
  if (req.url === '/console-error' || req.url.startsWith('/console-error?')) {
    res.writeHead(200, {
      'Content-Type': 'text/html; charset=utf-8',
      'Cache-Control': 'no-store'
    });
    res.end(CONSOLE_ERROR_PAGE);
    return;
  }
  res.writeHead(404, { 'Content-Type': 'text/plain' });
  res.end('not found');
});

server.listen(8765, '0.0.0.0', () => {
  console.log('CastWave test page: http://127.0.0.1:8765/  (emulator: http://10.0.2.2:8765/)');
  console.log('RadioInfo search stub: http://127.0.0.1:8765/search?name=jazz');
});

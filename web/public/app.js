const AD_DOMAINS = [
  'doubleclick.net', 'googlesyndication.com', 'googleadservices.com',
  'admob.com', 'applovin.com', 'unityads.unity3d.com', 'taboola.com',
  'outbrain.com', 'criteo.com', 'amazon-adsystem.com', 'adsterra.com',
  'popads.net', 'ads.youtube.com'
];

const TRACKER_DOMAINS = [
  'google-analytics.com', 'googletagmanager.com', 'pixel.facebook.com',
  'adjust.com', 'appsflyer.com', 'branch.io', 'mixpanel.com',
  'scorecardresearch.com', 'quantserve.com', 'analytics.tiktok.com'
];

const YT_VIDEO_DOMAINS = [
  'youtube.com', 'm.youtube.com', 'youtu.be', 'googlevideo.com'
];

function evaluateTarget(raw, blockYtVideos) {
  const input = raw.trim().toLowerCase();
  if (!input) return { blocked: false, reason: 'Enter a domain or URL to inspect' };

  if (input.includes('/shorts') || input.includes('youtube.com/shorts') || input.includes('youtu.be/shorts')) {
    return {
      blocked: true,
      reason: 'YouTube Shorts Shield (PERMANENT ON) — Blocked in Browser & Filter Engine'
    };
  }

  if (blockYtVideos && (input.includes('youtube.com/watch') || input.includes('youtu.be/') || YT_VIDEO_DOMAINS.some(d => input === d || input.endsWith('.' + d)))) {
    return {
      blocked: true,
      reason: 'YouTube Video Blocker (Toggle ON) — Blocked system-wide & in Prism Browser'
    };
  }

  const host = input.replace(/^https?:\/\//, '').split('/')[0].split(':')[0];
  if (AD_DOMAINS.some(d => host === d || host.endsWith('.' + d))) {
    return { blocked: true, reason: 'Blocked by Ads & Banners Shield (<1ms local 0.0.0.0)' };
  }
  if (TRACKER_DOMAINS.some(d => host === d || host.endsWith('.' + d))) {
    return { blocked: true, reason: 'Blocked by Trackers & Telemetry Shield' };
  }
  if (host.startsWith('ads.') || host.startsWith('ad.') || host.startsWith('telemetry.')) {
    return { blocked: true, reason: 'Blocked by Brave Aggressive Heuristic Shield' };
  }
  return { blocked: false, reason: 'Allowed — Resolved via Encrypted DoH' };
}

function updateSimulator() {
  const inputEl = document.getElementById('simInput');
  const toggleEl = document.getElementById('ytVideoToggle');
  const targetEl = document.getElementById('simTarget');
  const reasonEl = document.getElementById('simReason');
  const badgeEl = document.getElementById('simBadge');

  const res = evaluateTarget(inputEl.value, toggleEl.checked);
  targetEl.textContent = inputEl.value.trim() || '—';
  reasonEl.textContent = res.reason;
  badgeEl.textContent = res.blocked ? 'BLOCKED' : 'ALLOWED';
  badgeEl.className = res.blocked ? 'badge-blocked' : 'badge-allowed';
}

document.getElementById('simBtn')?.addEventListener('click', updateSimulator);
document.getElementById('ytVideoToggle')?.addEventListener('change', updateSimulator);
document.getElementById('simInput')?.addEventListener('keydown', (e) => {
  if (e.key === 'Enter') updateSimulator();
});

document.querySelectorAll('.preset-chip').forEach((btn) => {
  btn.addEventListener('click', () => {
    const inputEl = document.getElementById('simInput');
    inputEl.value = btn.getAttribute('data-test') || '';
    updateSimulator();
  });
});

document.getElementById('copyShareBtn')?.addEventListener('click', async () => {
  const url = new URL('/PrismShield.apk', window.location.origin).href;
  try {
    await navigator.clipboard.writeText(url);
    const btn = document.getElementById('copyShareBtn');
    const prev = btn.textContent;
    btn.textContent = 'Copied APK URL!';
    setTimeout(() => { btn.textContent = prev; }, 2000);
  } catch (_) {}
});

// Fetch exact APK Content-Length via HEAD when hosted
fetch('/PrismShield.apk', { method: 'HEAD' })
  .then((res) => {
    const len = res.headers.get('content-length');
    if (len) {
      const mb = (parseInt(len, 10) / (1024 * 1024)).toFixed(1);
      const meta = document.getElementById('apkMeta');
      if (meta) meta.textContent = `PrismShield.apk • ${mb} MB • Android 7.0+`;
    }
  })
  .catch(() => {});

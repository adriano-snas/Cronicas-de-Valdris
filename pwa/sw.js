const CACHE_VERSION = 'valdris-pwa-v1.0.3';

const CORE_ASSETS = [
  './',
  './index.html',
  './privacidade.html',
  './manifest.webmanifest',
  './styles.css',
  './version.js',
  './app.js',
  './i18n/strings.js',
  './engine/mutation.js',
  './engine/rules.js',
  './engine/storage.js',
  './data/felgrims_peak_pt_br.json',
  './data/felgrims_peak_en.json',
  './data/felgrims_peak_es.json',
  './data/book2_prologue_pt_br.json',
  './data/book2_prologue_en.json',
  './data/book2_prologue_es.json',
  './assets/icons/icon-192.png',
  './assets/icons/icon-512.png',
  './assets/icons/icon-maskable-192.png',
  './assets/icons/icon-maskable-512.png',
  './assets/icons/apple-touch-icon.png',
  './assets/images/hero_peak.jpg',
  './assets/images/book2_cover.jpg',
  './assets/images/act_oakhaven.jpg',
  './assets/images/act_fortress.jpg',
  './assets/images/act_sanctum.jpg',
  './assets/images/boss_malakor.jpg',
  './assets/images/boss_bone_general.jpg',
  './assets/images/boss_troll.jpg',
];

self.addEventListener('install', (event) => {
  event.waitUntil(
    caches.open(CACHE_VERSION).then((cache) => cache.addAll(CORE_ASSETS)).then(() => self.skipWaiting())
  );
});

self.addEventListener('activate', (event) => {
  event.waitUntil(
    caches.keys()
      .then((keys) => Promise.all(keys.filter((k) => k !== CACHE_VERSION).map((k) => caches.delete(k))))
      .then(() => self.clients.claim())
  );
});

self.addEventListener('fetch', (event) => {
  const req = event.request;
  if (req.method !== 'GET') return;

  const url = new URL(req.url);
  // Skip external Firebase / Google APIs so cloud sync uses live network when online
  if (url.origin !== self.location.origin) return;

  event.respondWith(
    caches.match(req).then((cached) => {
      if (cached) {
        // Revalidate silently in background when online
        fetch(req)
          .then((fresh) => {
            if (fresh && fresh.ok) {
              caches.open(CACHE_VERSION).then((cache) => cache.put(req, fresh.clone()));
            }
          })
          .catch(() => {});
        return cached;
      }
      return fetch(req)
        .then((res) => {
          if (res && res.ok) {
            const copy = res.clone();
            caches.open(CACHE_VERSION).then((cache) => cache.put(req, copy));
          }
          return res;
        })
        .catch(() => {
          if (req.mode === 'navigate') {
            return caches.match('./index.html');
          }
          return new Response('Offline', { status: 503, statusText: 'Offline' });
        });
    })
  );
});

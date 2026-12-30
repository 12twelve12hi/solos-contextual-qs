const CACHE_NAME = 'solos-astra-v3';
const ASSETS = [
  './',
  './index.html',
  './manifest.json',
  './icons/icon.svg',
  './data/contextual-shortcuts.json',
  './data/app-archetypes.json',
  './styles/tokens.css',
  './styles/base.css',
  './styles/perm-abc.css',
  './styles/perm-de.css',
  './styles/ink-checklist.css',
  './styles/io-pillars.css',
  './styles/image-occlusion.css',
  './js/icons.js',
  './js/io/captured-artifact.js',
  './js/ai-composer.js',
  './js/store.js',
  './js/shim-runtime.js',
  './js/app-simulator.js',
  './js/io/io-input-engine.js',
  './js/io/io-view-engine.js',
  './js/io/io-applet-engine.js',
  './js/io/io-output-engine.js',
  './js/io/image-occlusion-modal.js',
  './js/customize-modal.js',
  './js/ink-checklist-modal.js',
  './js/permutations/perm-a-carousel.js',
  './js/permutations/perm-b-context-peek.js',
  './js/permutations/perm-c-card-widgets.js',
  './js/permutations/perm-d-thumb-spine.js',
  './js/permutations/perm-e-ambient-forge.js',
  './js/main.js'
];

self.addEventListener('install', (event) => {
  event.waitUntil(
    caches.open(CACHE_NAME).then((cache) =>
      Promise.allSettled(ASSETS.map((url) => cache.add(url)))
    )
  );
  self.skipWaiting();
});

self.addEventListener('activate', (event) => {
  event.waitUntil(
    caches.keys().then((keys) =>
      Promise.all(keys.filter((k) => k !== CACHE_NAME).map((k) => caches.delete(k)))
    )
  );
  self.clients.claim();
});

self.addEventListener('fetch', (event) => {
  if (event.request.method !== 'GET') return;
  event.respondWith(
    caches.match(event.request).then((cached) => {
      const network = fetch(event.request)
        .then((res) => {
          if (res && res.status === 200) {
            const copy = res.clone();
            caches.open(CACHE_NAME).then((c) => c.put(event.request, copy));
          }
          return res;
        })
        .catch(() => cached);
      return cached || network;
    })
  );
});

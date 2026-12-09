/* Temporary killer SW: clear all caches, unregister, force reload */
self.addEventListener('install', (event) => {
  self.skipWaiting();
});

self.addEventListener('activate', (event) => {
  event.waitUntil((async () => {
    try {
      const keys = await caches.keys();
      await Promise.all(keys.map((key) => caches.delete(key)));
    } catch (_) {}

    try {
      await self.registration.unregister();
    } catch (_) {}

    try {
      const clientsList = await self.clients.matchAll({ type: 'window', includeUncontrolled: true });
      await Promise.all(
        clientsList.map((client) => {
          const url = new URL(client.url);
          url.searchParams.set('v', '20261209g');
          return client.navigate(url.toString());
        })
      );
    } catch (_) {}

    await self.clients.claim();
  })());
});

self.addEventListener('fetch', (event) => {
  event.respondWith(fetch(event.request));
});

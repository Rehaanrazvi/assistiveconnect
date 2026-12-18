// Service worker: keeps a copy of the app's pages so they open even with a weak connection.
// It never stores /api calls, so SOS, requests and login always go to the server.
const CACHE = 'assistiveconnect-v1';
const SHELL = [
    '/index.html', '/dashboard.html', '/caregiver.html', '/admin.html',
    '/css/app.css',
    '/js/api.js', '/js/accessibility.js', '/js/speech.js', '/js/voice.js',
    '/js/login.js', '/js/dashboard.js', '/js/caregiver.js', '/js/admin.js',
    '/icons/icon-192.png', '/icons/icon-512.png'
];

self.addEventListener('install', (event) => {
    event.waitUntil(caches.open(CACHE).then((cache) => cache.addAll(SHELL)));
    self.skipWaiting();
});

self.addEventListener('activate', (event) => {
    event.waitUntil(
        caches.keys().then((keys) =>
            Promise.all(keys.filter((k) => k !== CACHE).map((k) => caches.delete(k)))
        )
    );
    self.clients.claim();
});

self.addEventListener('fetch', (event) => {
    const url = new URL(event.request.url);
    // Only handle our own GET requests for pages and files, never the API
    if (event.request.method !== 'GET' || url.origin !== location.origin
        || url.pathname.startsWith('/api/') || url.searchParams.has('token')) {
        return;
    }
    // Network first, so you always get the newest files; fall back to the saved copy if offline
    event.respondWith(
        fetch(event.request)
            .then((response) => {
                const copy = response.clone();
                caches.open(CACHE).then((cache) => cache.put(event.request, copy));
                return response;
            })
            .catch(() => caches.match(event.request))
    );
});
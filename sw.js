/* Deutsch lernen — service worker: works offline.
   After changing any file except index.html, raise VERSION so phones download the new files. */
const VERSION='deutsch-v18';
const ASSETS=["./", "index.html", "fonts.css", "manifest.webmanifest", "icon-192.png", "icon-512.png", "icon-maskable-192.png", "icon-maskable-512.png", "apple-touch-icon.png", "favicon-64.png", "fira-sans-condensed-cyrillic-600-normal.woff2", "fira-sans-condensed-cyrillic-700-normal.woff2", "fira-sans-condensed-latin-600-normal.woff2", "fira-sans-condensed-latin-700-normal.woff2", "fira-sans-cyrillic-400-normal.woff2", "fira-sans-cyrillic-500-normal.woff2", "fira-sans-cyrillic-600-normal.woff2", "fira-sans-cyrillic-700-normal.woff2", "fira-sans-latin-400-normal.woff2", "fira-sans-latin-500-normal.woff2", "fira-sans-latin-600-normal.woff2", "fira-sans-latin-700-normal.woff2"];
self.addEventListener('install',e=>{e.waitUntil(caches.open(VERSION).then(c=>c.addAll(ASSETS)).then(()=>self.skipWaiting()))});
self.addEventListener('activate',e=>{e.waitUntil(caches.keys().then(ks=>Promise.all(ks.filter(k=>k!==VERSION).map(k=>caches.delete(k)))).then(()=>self.clients.claim()))});
self.addEventListener('fetch',e=>{
  const r=e.request;if(r.method!=='GET')return;
  const url=new URL(r.url);if(url.origin!==location.origin)return;
  /* the page itself: fresh from the network when online, saved copy when offline */
  if(r.mode==='navigate'||url.pathname.endsWith('/')||url.pathname.endsWith('/index.html')){
    e.respondWith(fetch(r).then(res=>{if(res.ok){const copy=res.clone();caches.open(VERSION).then(c=>c.put('index.html',copy))}return res}).catch(()=>caches.match('index.html').then(m=>m||caches.match('./'))));
    return;
  }
  /* fonts, icons, manifest: saved copy first */
  e.respondWith(caches.match(r).then(m=>m||fetch(r).then(res=>{if(res.ok){const copy=res.clone();caches.open(VERSION).then(c=>c.put(r,copy))}return res})));
});

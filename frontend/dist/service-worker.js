const CACHE_NAME = 'muse-reg-shell-c29511a802'
const PRECACHE_URLS = ["/","/static/assets/index-tONYF7L6.css","/static/assets/Dashboard-RzFJiMaa.css","/static/assets/Import-mLKOlM2W.css","/static/assets/Register-Btv6LlxB.css","/static/assets/LogPanel-CJrJB9VU.css","/static/assets/Registered-Coan3y7g.css","/static/assets/StatusDot-r9qJQ3Wo.css","/static/assets/FailedEmails-Bkhp1lST.css","/static/assets/MailConfig-BwmBdKm5.css","/static/assets/FooterToolbar-BIoCsyrv.css","/static/assets/Help-BwqkkN8X.css","/static/assets/About-CTYa0TZv.css","/static/assets/index-KTpM0lus.js","/static/assets/Dashboard-D5mvfQYe.js","/static/assets/Import-Cji-Oa9w.js","/static/assets/InvitePool-fGDKAUYr.js","/static/assets/Register-BGxxt7qv.js","/static/assets/AutoLoop-BSbLH7nt.js","/static/assets/status-B7lutF8r.js","/static/assets/LogPanel-Cg0JQVIM.js","/static/assets/ProxyPool-ByfmopC3.js","/static/assets/index-BEJ903Wl.js","/static/assets/Pool-rv0rdC6J.js","/static/assets/Registered-CbMahlQL.js","/static/assets/index-BDkTp01x.js","/static/assets/useCredentials-DYJvN4XR.js","/static/assets/usePaginatedList-BaQi_7K0.js","/static/assets/index-Dgx3U7iW.js","/static/assets/Runs-BhIGJxQl.js","/static/assets/StatusDot-BX7lK13E.js","/static/assets/index-BsXg7gHY.js","/static/assets/FailedEmails-ClKiHnAV.js","/static/assets/index-DFNuje45.js","/static/assets/ProxySelect-CtmJI-PQ.js","/static/assets/form-CMZcWBkc.js","/static/assets/proxy-KA6DFU8G.js","/static/assets/useConfirm-Db-o6NQX.js","/static/assets/time-Cal1EvLy.js","/static/assets/index-uIhQjBpn.js","/static/assets/index-DM7DWhgW.js","/static/assets/MailConfig-BgfSXqeR.js","/static/assets/TwoFactorConfig-nDKlOZQo.js","/static/assets/index-ClNS4wyG.js","/static/assets/validator-Bb_r5wbu.js","/static/assets/FooterToolbar-BgRdaQxO.js","/static/assets/settings-COatPow1.js","/static/assets/index-B6zlnvET.js","/static/assets/directive-B11Byu6i.js","/static/assets/index-q5BoiL8D.js","/static/assets/Help-Iv1C1zaj.js","/static/assets/index-hHcohZOd.js","/static/assets/About-B9LXYPn7.js","/static/manifest.webmanifest","/static/icons/muse-reg.svg"]

self.addEventListener('install', (event) => {
  event.waitUntil(
    caches.open(CACHE_NAME)
      .then((cache) => cache.addAll(PRECACHE_URLS))
      .then(() => self.skipWaiting()),
  )
})

self.addEventListener('activate', (event) => {
  event.waitUntil(
    caches.keys()
      .then((keys) => Promise.all(
        keys
          .filter((key) => key.startsWith('muse-reg-shell-') && key !== CACHE_NAME)
          .map((key) => caches.delete(key)),
      ))
      .then(() => self.clients.claim()),
  )
})

self.addEventListener('fetch', (event) => {
  const request = event.request
  const url = new URL(request.url)

  if (
    request.method !== 'GET'
    || url.origin !== self.location.origin
    || url.pathname === '/api'
    || url.pathname.startsWith('/api/')
  ) return

  if (request.mode === 'navigate') {
    event.respondWith(
      fetch(request)
        .then((response) => response.status === 404 ? caches.match('/') : response)
        .catch(async () => (await caches.match('/')) || Response.error()),
    )
    return
  }

  if (url.pathname.startsWith('/static/')) {
    event.respondWith(
      caches.match(request).then((cached) => cached || fetch(request).then((response) => {
        if (response.ok) {
          caches.open(CACHE_NAME).then((cache) => cache.put(request, response.clone()))
        }
        return response
      })),
    )
  }
})

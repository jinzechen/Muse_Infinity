const CACHE_NAME = 'muse-reg-shell-8c1a8d1e53'
const PRECACHE_URLS = ["/","/static/assets/index-tONYF7L6.css","/static/assets/Dashboard-RzFJiMaa.css","/static/assets/Import-mLKOlM2W.css","/static/assets/Register-Btv6LlxB.css","/static/assets/LogPanel-CJrJB9VU.css","/static/assets/Registered-Coan3y7g.css","/static/assets/StatusDot-r9qJQ3Wo.css","/static/assets/FailedEmails-Bkhp1lST.css","/static/assets/MailConfig-BwmBdKm5.css","/static/assets/FooterToolbar-BIoCsyrv.css","/static/assets/Help-BwqkkN8X.css","/static/assets/About-CTYa0TZv.css","/static/assets/index-D_T2fupc.js","/static/assets/Dashboard-DuL2p6RO.js","/static/assets/Import-C5x2qjoA.js","/static/assets/InvitePool-B44WKR_-.js","/static/assets/Register-DBvB_-rn.js","/static/assets/AutoLoop-MYEe6Mkk.js","/static/assets/status-CUauRGxN.js","/static/assets/LogPanel-C-OwMjG4.js","/static/assets/ProxyPool-CLVJX82j.js","/static/assets/index-C99kj7pZ.js","/static/assets/Pool-Dn-h6iTs.js","/static/assets/Registered-BiqsZVAW.js","/static/assets/index-Dh_PXrbx.js","/static/assets/useCredentials-BJkHMRDb.js","/static/assets/usePaginatedList-CkBUNjrY.js","/static/assets/index-CXa4aaWK.js","/static/assets/Runs-C9TpoRyv.js","/static/assets/StatusDot-DGzjeMXf.js","/static/assets/index-B-cRpca2.js","/static/assets/FailedEmails-B9x2ZFib.js","/static/assets/index-Ca2Ja-Bs.js","/static/assets/ProxySelect-DPNsvHoR.js","/static/assets/form-Chf3LmoQ.js","/static/assets/proxy-mTyOTyah.js","/static/assets/useConfirm-BfIJhOQu.js","/static/assets/time-Cal1EvLy.js","/static/assets/index-waKtwxg5.js","/static/assets/index-BV35yfgD.js","/static/assets/MailConfig-DkJKd2tz.js","/static/assets/TwoFactorConfig-B06Xs9kw.js","/static/assets/index-CpBGbKwA.js","/static/assets/validator-Dr1afZby.js","/static/assets/FooterToolbar-CHelkeMN.js","/static/assets/settings-DjaLaewf.js","/static/assets/index-B-lq-Q4t.js","/static/assets/directive-gIyJf0_e.js","/static/assets/index-Dhv985S-.js","/static/assets/Help-Bj8j5srz.js","/static/assets/index-BV69FPcB.js","/static/assets/About-C5gfAfxK.js","/static/manifest.webmanifest","/static/icons/muse-reg.svg"]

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

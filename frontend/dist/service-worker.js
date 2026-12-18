const CACHE_NAME = 'muse-reg-shell-6f119bf451'
const PRECACHE_URLS = ["/","/static/assets/index-tONYF7L6.css","/static/assets/Dashboard-RzFJiMaa.css","/static/assets/Import-mLKOlM2W.css","/static/assets/Register-DjUQtCRL.css","/static/assets/LogPanel-CJrJB9VU.css","/static/assets/Registered-BXQT4d6X.css","/static/assets/StatusDot-r9qJQ3Wo.css","/static/assets/FailedEmails-Bkhp1lST.css","/static/assets/MailConfig-BwmBdKm5.css","/static/assets/FooterToolbar-BIoCsyrv.css","/static/assets/Help-BwqkkN8X.css","/static/assets/About-CTYa0TZv.css","/static/assets/index-C4b9kU89.js","/static/assets/Dashboard-BpoYDq_k.js","/static/assets/Import-YRzImhg3.js","/static/assets/InvitePool-Dth9gC0f.js","/static/assets/Register-jNeBPk5W.js","/static/assets/AutoLoop-BXk6X_Zb.js","/static/assets/status-BLCawO-4.js","/static/assets/LogPanel-CmZH6tz6.js","/static/assets/ProxyPool-wtMnLN1u.js","/static/assets/index-D1h8-2ts.js","/static/assets/Pool-DVXVJVwI.js","/static/assets/Registered-JdCFBF36.js","/static/assets/index-Dghox8Hk.js","/static/assets/useCredentials-UI2UQHFq.js","/static/assets/usePaginatedList-Bn0B7ngu.js","/static/assets/index-DEn9VNlL.js","/static/assets/Runs-1GL_tjQ0.js","/static/assets/StatusDot-vC7foMbl.js","/static/assets/index-DeyIQHKJ.js","/static/assets/FailedEmails-VatjUzuy.js","/static/assets/index-BMd6-9Nc.js","/static/assets/ProxySelect-nmh5R69O.js","/static/assets/form-Cf76KJh3.js","/static/assets/proxy-DoZGo3PQ.js","/static/assets/useConfirm-CGSIBW-H.js","/static/assets/time-Cal1EvLy.js","/static/assets/index-BEootuG1.js","/static/assets/index-JazE4Ded.js","/static/assets/MailConfig-BVYuwTEp.js","/static/assets/TwoFactorConfig-BZ7rS94K.js","/static/assets/index-BiBtovav.js","/static/assets/validator-d4AZskeo.js","/static/assets/FooterToolbar-DRiuIC6D.js","/static/assets/settings-BJ6cRptk.js","/static/assets/index-BEYeUjnv.js","/static/assets/directive-CT-d3ubm.js","/static/assets/index-DBUY3mfb.js","/static/assets/Help-66uVBbOU.js","/static/assets/index-Ds84SE9O.js","/static/assets/About-ByBrLYSK.js","/static/manifest.webmanifest","/static/icons/muse-reg.svg"]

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

const CACHE_NAME = 'muse-reg-shell-e3e3322ecd'
const PRECACHE_URLS = ["/","/static/assets/index--G_YwziR.css","/static/assets/Dashboard-RzFJiMaa.css","/static/assets/Import-mLKOlM2W.css","/static/assets/Register-DjUQtCRL.css","/static/assets/LogPanel-CJrJB9VU.css","/static/assets/Registered-BXQT4d6X.css","/static/assets/StatusDot-r9qJQ3Wo.css","/static/assets/FailedEmails-DbrtHtzq.css","/static/assets/MailConfig-BwmBdKm5.css","/static/assets/FooterToolbar-BIoCsyrv.css","/static/assets/Help-BwqkkN8X.css","/static/assets/About-Blnlyl9_.css","/static/assets/index-DhlbyXGa.js","/static/assets/Dashboard-CdWW1L-f.js","/static/assets/Import-3Qe4neVf.js","/static/assets/InvitePool-CV6m3CFr.js","/static/assets/Register-wuwKCF__.js","/static/assets/AutoLoop-D3Q97ugZ.js","/static/assets/status-NgWenyQm.js","/static/assets/LogPanel-BG6D7d6u.js","/static/assets/ProxyPool-EJGQD6Zn.js","/static/assets/index-CR2ruuI0.js","/static/assets/Pool-BkxntHpR.js","/static/assets/Registered-B3LX41jO.js","/static/assets/index-DgC-3NLt.js","/static/assets/useCredentials-CeAONgZE.js","/static/assets/usePaginatedList-CVbXUwRo.js","/static/assets/index-EHW2blHi.js","/static/assets/Runs-DJFZRjuD.js","/static/assets/StatusDot-CFUJMi4t.js","/static/assets/index-ZIsagPtb.js","/static/assets/FailedEmails-D8qETE3z.js","/static/assets/index-D8_0Ggex.js","/static/assets/ProxySelect-BBBfyJ8K.js","/static/assets/form-8jO9go7E.js","/static/assets/proxy-CwjIJzoc.js","/static/assets/useConfirm-KMv53Svk.js","/static/assets/time-Cal1EvLy.js","/static/assets/index-B3DaUvbD.js","/static/assets/index-B98Q8zau.js","/static/assets/MailConfig-Ba5QI4UQ.js","/static/assets/TwoFactorConfig-CLVxZjfh.js","/static/assets/index-DErDwLXy.js","/static/assets/validator-BL9DGtB_.js","/static/assets/FooterToolbar-Dd-PPouw.js","/static/assets/settings-DWES9IPK.js","/static/assets/index-CcFxiq9l.js","/static/assets/directive-n2AKr44z.js","/static/assets/index-BTS0yDfU.js","/static/assets/Help-BcomyEf7.js","/static/assets/index-CZqdHXKn.js","/static/assets/About-DXxfBosF.js","/static/manifest.webmanifest","/static/icons/muse-reg.svg"]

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

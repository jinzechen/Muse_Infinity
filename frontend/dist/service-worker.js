const CACHE_NAME = 'muse-reg-shell-345eb44d7a'
const PRECACHE_URLS = ["/","/static/assets/index-tONYF7L6.css","/static/assets/Dashboard-RzFJiMaa.css","/static/assets/Import-mLKOlM2W.css","/static/assets/Register-Btv6LlxB.css","/static/assets/LogPanel-CJrJB9VU.css","/static/assets/Registered-Coan3y7g.css","/static/assets/StatusDot-r9qJQ3Wo.css","/static/assets/FailedEmails-Bkhp1lST.css","/static/assets/MailConfig-BwmBdKm5.css","/static/assets/FooterToolbar-BIoCsyrv.css","/static/assets/Help-BwqkkN8X.css","/static/assets/About-CTYa0TZv.css","/static/assets/index-Cs69nax-.js","/static/assets/Dashboard-DwKM2D2U.js","/static/assets/Import-rZN_Yc0q.js","/static/assets/InvitePool-_3DeOipK.js","/static/assets/Register-vMwVaoN7.js","/static/assets/AutoLoop-BiOTdkrO.js","/static/assets/status-CtpGYvQ6.js","/static/assets/LogPanel-t3H83Ts7.js","/static/assets/ProxyPool-D2zj5Wn3.js","/static/assets/index-XtXIUosX.js","/static/assets/Pool-BKWtvHL9.js","/static/assets/Registered-eDBB1TTr.js","/static/assets/index-CLDw2aC4.js","/static/assets/useCredentials-Dqb6osJ1.js","/static/assets/usePaginatedList-C4o5p3Vi.js","/static/assets/index-tJOgnN5X.js","/static/assets/Runs-j2dcRrMf.js","/static/assets/StatusDot-CrNbBV-k.js","/static/assets/index-DSXdqIiI.js","/static/assets/FailedEmails-Bq5MhZ2A.js","/static/assets/index-DBeMYD5Q.js","/static/assets/ProxySelect-CcbLngkQ.js","/static/assets/form-uFQAQhD9.js","/static/assets/proxy-BotQ1c2z.js","/static/assets/useConfirm-ZR_ZUj2F.js","/static/assets/time-Cal1EvLy.js","/static/assets/index-CpN_vhd_.js","/static/assets/index-B3RKpd9e.js","/static/assets/MailConfig-bp6EIoIR.js","/static/assets/TwoFactorConfig-B3nPGpuy.js","/static/assets/index-BG8kFUp1.js","/static/assets/validator-CfepraqM.js","/static/assets/FooterToolbar-B7IQ_dsR.js","/static/assets/settings-DbKSUYCA.js","/static/assets/index-Dv9ALMpj.js","/static/assets/directive-3TrYQmtW.js","/static/assets/index-sK_Xpkzq.js","/static/assets/Help-ae4c_osm.js","/static/assets/index-DXkkIiDo.js","/static/assets/About-2KKBc2cA.js","/static/manifest.webmanifest","/static/icons/muse-reg.svg"]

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

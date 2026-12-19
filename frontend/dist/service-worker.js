const CACHE_NAME = 'muse-reg-shell-8ead421751'
const PRECACHE_URLS = ["/","/static/assets/index-tONYF7L6.css","/static/assets/Dashboard-RzFJiMaa.css","/static/assets/Import-mLKOlM2W.css","/static/assets/Register-Btv6LlxB.css","/static/assets/LogPanel-CJrJB9VU.css","/static/assets/Registered-Coan3y7g.css","/static/assets/StatusDot-r9qJQ3Wo.css","/static/assets/FailedEmails-Bkhp1lST.css","/static/assets/MailConfig-BwmBdKm5.css","/static/assets/FooterToolbar-BIoCsyrv.css","/static/assets/Help-BwqkkN8X.css","/static/assets/About-CTYa0TZv.css","/static/assets/index-QHrYSaIu.js","/static/assets/Dashboard-fkLEO9t6.js","/static/assets/Import-BYWCzeyV.js","/static/assets/InvitePool-et9rrVhq.js","/static/assets/Register-DVhnXSpx.js","/static/assets/AutoLoop-CVSbw9-D.js","/static/assets/status-BWTsaoTd.js","/static/assets/LogPanel-DV_pkUDJ.js","/static/assets/ProxyPool-ByTCAVIf.js","/static/assets/index-8o1EX_71.js","/static/assets/Pool-CEmKGTgC.js","/static/assets/Registered-DoMShAvP.js","/static/assets/index-CIeYB1Cu.js","/static/assets/useCredentials-CS1DU2uj.js","/static/assets/usePaginatedList-Ct0EJZ-8.js","/static/assets/index-B6hIlypj.js","/static/assets/Runs-CYWIrVEi.js","/static/assets/StatusDot-DxxxD9Ri.js","/static/assets/index-CYB91LQm.js","/static/assets/FailedEmails-IVq7kvRK.js","/static/assets/index-DGFoxLfj.js","/static/assets/ProxySelect-BR6fDsuQ.js","/static/assets/form-D9EBSxTw.js","/static/assets/proxy-Cflh7ja5.js","/static/assets/useConfirm-vRAwDLk6.js","/static/assets/time-Cal1EvLy.js","/static/assets/index-DdlXeJ45.js","/static/assets/index-Dqham6yY.js","/static/assets/MailConfig-CM9xgEJC.js","/static/assets/TwoFactorConfig-BjVgCDA5.js","/static/assets/index-Da3qZ077.js","/static/assets/validator-BzHgPtRa.js","/static/assets/FooterToolbar-DmQ9PMYF.js","/static/assets/settings-h7P2tf_2.js","/static/assets/index-HJmjUwD_.js","/static/assets/directive-BzmzpbYB.js","/static/assets/index-CsV2tRjF.js","/static/assets/Help-HjzaJlJp.js","/static/assets/index-CFlSXw5U.js","/static/assets/About-DIqOQAlm.js","/static/manifest.webmanifest","/static/icons/muse-reg.svg"]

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

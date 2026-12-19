const CACHE_NAME = 'muse-reg-shell-0a391f3bad'
const PRECACHE_URLS = ["/","/static/assets/index-tONYF7L6.css","/static/assets/Dashboard-RzFJiMaa.css","/static/assets/Import-mLKOlM2W.css","/static/assets/Register-Btv6LlxB.css","/static/assets/LogPanel-CJrJB9VU.css","/static/assets/Registered-Coan3y7g.css","/static/assets/StatusDot-r9qJQ3Wo.css","/static/assets/FailedEmails-Bkhp1lST.css","/static/assets/MailConfig-BwmBdKm5.css","/static/assets/FooterToolbar-BIoCsyrv.css","/static/assets/Help-BwqkkN8X.css","/static/assets/About-CTYa0TZv.css","/static/assets/index-CY3mR86s.js","/static/assets/Dashboard-18Eak2Rq.js","/static/assets/Import-CA0qtKV0.js","/static/assets/InvitePool-BTa1MVXB.js","/static/assets/Register-DHJdj5Yg.js","/static/assets/AutoLoop-CYdh1TYx.js","/static/assets/status-CNPJVaVO.js","/static/assets/LogPanel-BTXnTCIp.js","/static/assets/ProxyPool-fhX3aq07.js","/static/assets/index-C3ZYFUf6.js","/static/assets/Pool-CHdgXOgS.js","/static/assets/Registered-CI9hyP-O.js","/static/assets/index-CGPUYxzL.js","/static/assets/useCredentials-P8rn0O3o.js","/static/assets/usePaginatedList-B4BoKdBz.js","/static/assets/index-w17UYbZp.js","/static/assets/Runs-BSF_21gl.js","/static/assets/StatusDot-CTtSVisU.js","/static/assets/index-L_HpLHne.js","/static/assets/FailedEmails-2lryHBy0.js","/static/assets/index-BWF9jL9h.js","/static/assets/ProxySelect-DQWdEliT.js","/static/assets/form-vCAcCdNu.js","/static/assets/proxy-C5cH8fqW.js","/static/assets/useConfirm-vs_YYApG.js","/static/assets/time-Cal1EvLy.js","/static/assets/index-CVbZsJGF.js","/static/assets/index-BO9at-oB.js","/static/assets/MailConfig-UK0SJQPd.js","/static/assets/TwoFactorConfig-BKBHVxxV.js","/static/assets/index-CNFWYt56.js","/static/assets/validator-BdxvZf2Q.js","/static/assets/FooterToolbar-DOLD8NDW.js","/static/assets/settings-sN26IuNJ.js","/static/assets/index-CwYYGILy.js","/static/assets/directive-XmAFQ898.js","/static/assets/index-17ZxUOh8.js","/static/assets/Help-MxUSbc0m.js","/static/assets/index-CKI6Q7Nv.js","/static/assets/About-ChsovvHn.js","/static/manifest.webmanifest","/static/icons/muse-reg.svg"]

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

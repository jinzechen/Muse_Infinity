const CACHE_NAME = 'muse-reg-shell-8c7e60b84d'
const PRECACHE_URLS = ["/","/static/assets/index-tONYF7L6.css","/static/assets/Dashboard-RzFJiMaa.css","/static/assets/Import-mLKOlM2W.css","/static/assets/Register-DjUQtCRL.css","/static/assets/LogPanel-CJrJB9VU.css","/static/assets/Registered-Coan3y7g.css","/static/assets/StatusDot-r9qJQ3Wo.css","/static/assets/FailedEmails-Bkhp1lST.css","/static/assets/MailConfig-BwmBdKm5.css","/static/assets/FooterToolbar-BIoCsyrv.css","/static/assets/Help-BwqkkN8X.css","/static/assets/About-CTYa0TZv.css","/static/assets/index-DyVaGi1m.js","/static/assets/Dashboard-uXSTmJ3Y.js","/static/assets/Import-BRZ-AJFO.js","/static/assets/InvitePool-CXZRI2LA.js","/static/assets/Register-AnHNsS02.js","/static/assets/AutoLoop-Dx7oiJED.js","/static/assets/status-CwzeRZqi.js","/static/assets/LogPanel-CA9ZanKZ.js","/static/assets/ProxyPool-DG3hoj6g.js","/static/assets/index-BzUrd2Dr.js","/static/assets/Pool-kGeoUqrH.js","/static/assets/Registered-Dt-syY2L.js","/static/assets/index-ky9LKTcd.js","/static/assets/useCredentials-CBNQoPZJ.js","/static/assets/usePaginatedList-Du0UdxjE.js","/static/assets/index-DgNEDnnW.js","/static/assets/Runs-vy9FdgYb.js","/static/assets/StatusDot-BHcGlAC4.js","/static/assets/index-BbnJU4Y5.js","/static/assets/FailedEmails-DeQLEFwP.js","/static/assets/index-CV9W-d8s.js","/static/assets/ProxySelect-X_Kt19ol.js","/static/assets/form-B1RRuS7Q.js","/static/assets/proxy-B379RwVK.js","/static/assets/useConfirm-CCMF86ix.js","/static/assets/time-Cal1EvLy.js","/static/assets/index-Dv2h-hFd.js","/static/assets/index-CSQcBSct.js","/static/assets/MailConfig-CXvte3_T.js","/static/assets/TwoFactorConfig-DYvkZWh7.js","/static/assets/index-9Hh3sbQZ.js","/static/assets/validator-CvRP6CeN.js","/static/assets/FooterToolbar-DbBWd4Ah.js","/static/assets/settings-pp4dYbF3.js","/static/assets/index-drIJCQPY.js","/static/assets/directive-D9vMJhUx.js","/static/assets/index-CgNtV-uD.js","/static/assets/Help-DkT2Vo2z.js","/static/assets/index-HIfF-Hrc.js","/static/assets/About-L9dHPIQy.js","/static/manifest.webmanifest","/static/icons/muse-reg.svg"]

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

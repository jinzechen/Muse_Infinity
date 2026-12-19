const CACHE_NAME = 'muse-reg-shell-ef9e7af6e4'
const PRECACHE_URLS = ["/","/static/assets/index-tONYF7L6.css","/static/assets/Dashboard-RzFJiMaa.css","/static/assets/Import-mLKOlM2W.css","/static/assets/Register-Btv6LlxB.css","/static/assets/LogPanel-CJrJB9VU.css","/static/assets/Registered-Coan3y7g.css","/static/assets/StatusDot-r9qJQ3Wo.css","/static/assets/FailedEmails-Bkhp1lST.css","/static/assets/MailConfig-BwmBdKm5.css","/static/assets/FooterToolbar-BIoCsyrv.css","/static/assets/Help-BwqkkN8X.css","/static/assets/About-CTYa0TZv.css","/static/assets/index-C0Mm3s8Z.js","/static/assets/Dashboard-B6Kdz0f7.js","/static/assets/Import-CGoC4B8h.js","/static/assets/InvitePool-CuYKTRqH.js","/static/assets/Register-BX_ou4_8.js","/static/assets/AutoLoop-D03bRgIi.js","/static/assets/status-DpTYaGT8.js","/static/assets/LogPanel-B8QaTz1n.js","/static/assets/ProxyPool-DlW7lY3_.js","/static/assets/index-CEjkjymx.js","/static/assets/Pool-BGOWCWSD.js","/static/assets/Registered-DPRp1PUj.js","/static/assets/index-QgAZwWmC.js","/static/assets/useCredentials-CBHq9WWb.js","/static/assets/usePaginatedList-f2dLpOak.js","/static/assets/index-Ci9xybzF.js","/static/assets/Runs-Dc3nD4tK.js","/static/assets/StatusDot-8hOooNEo.js","/static/assets/index-DfqNLoVN.js","/static/assets/FailedEmails-CqKCfVM_.js","/static/assets/index-QUmogzAt.js","/static/assets/ProxySelect-DmK_aRdY.js","/static/assets/form-BpDgcN-L.js","/static/assets/proxy-CzmAhIeI.js","/static/assets/useConfirm-BOZMUhVA.js","/static/assets/time-Cal1EvLy.js","/static/assets/index-oAA88VQ2.js","/static/assets/index-nNWoTVrE.js","/static/assets/MailConfig-bD4LpGoN.js","/static/assets/TwoFactorConfig-CRZ5Btig.js","/static/assets/index-D71kd7zr.js","/static/assets/validator-B6w95DjI.js","/static/assets/FooterToolbar-CsPmEzRf.js","/static/assets/settings-BBC_mDI6.js","/static/assets/index-CiSQ7n13.js","/static/assets/directive-D2BQqH8x.js","/static/assets/index-_f1IyxbS.js","/static/assets/Help-DQMv9gMO.js","/static/assets/index-DKrD_fIF.js","/static/assets/About-D6rKaUWV.js","/static/manifest.webmanifest","/static/icons/muse-reg.svg"]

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

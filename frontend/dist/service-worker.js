const CACHE_NAME = 'muse-reg-shell-cb80730961'
const PRECACHE_URLS = ["/","/static/assets/index-tONYF7L6.css","/static/assets/Dashboard-RzFJiMaa.css","/static/assets/Import-mLKOlM2W.css","/static/assets/Register-Btv6LlxB.css","/static/assets/LogPanel-CJrJB9VU.css","/static/assets/Registered-Coan3y7g.css","/static/assets/StatusDot-r9qJQ3Wo.css","/static/assets/FailedEmails-Bkhp1lST.css","/static/assets/MailConfig-BwmBdKm5.css","/static/assets/FooterToolbar-BIoCsyrv.css","/static/assets/Help-BwqkkN8X.css","/static/assets/About-CTYa0TZv.css","/static/assets/index-WezHPj1G.js","/static/assets/Dashboard-BjDTtCET.js","/static/assets/Import-zQQfqJoK.js","/static/assets/InvitePool-BwzFKi6y.js","/static/assets/Register-DfXTgfAz.js","/static/assets/AutoLoop-DRXqiHAF.js","/static/assets/status-D67yQkSr.js","/static/assets/LogPanel-Cx4A2fYE.js","/static/assets/ProxyPool-DcaiXgH8.js","/static/assets/index-o-1y7AWS.js","/static/assets/Pool-BBNwhuS0.js","/static/assets/Registered-ulbjeeIb.js","/static/assets/index-C_jsqGaa.js","/static/assets/useCredentials-CgwQ0-Mw.js","/static/assets/usePaginatedList-D7SY9yUt.js","/static/assets/index-C2p6BWVz.js","/static/assets/Runs-BDF7XFbV.js","/static/assets/StatusDot-Eme8dT01.js","/static/assets/index-6kB8f6VC.js","/static/assets/FailedEmails-sO153OWL.js","/static/assets/index-BfMiTNaN.js","/static/assets/ProxySelect-DKdVYPUe.js","/static/assets/form-BNb8qwLc.js","/static/assets/proxy-NFkc0nPR.js","/static/assets/useConfirm-CM2BwWTq.js","/static/assets/time-Cal1EvLy.js","/static/assets/index-BxwjIxoR.js","/static/assets/index-C17WJ1OP.js","/static/assets/MailConfig-oblj8jPU.js","/static/assets/TwoFactorConfig-CNhyoZ8l.js","/static/assets/index-CR3qo82a.js","/static/assets/validator-Bd5K1XQa.js","/static/assets/FooterToolbar-BBrITkOI.js","/static/assets/settings-CAwQQqBw.js","/static/assets/index-Clqakdqj.js","/static/assets/directive-X6rRhz8z.js","/static/assets/index-O2DHruuk.js","/static/assets/Help-CZorXtQO.js","/static/assets/index-BWbG8Exz.js","/static/assets/About-UH656V0M.js","/static/manifest.webmanifest","/static/icons/muse-reg.svg"]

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

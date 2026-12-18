const CACHE_NAME = 'muse-reg-shell-91c2da7f17'
const PRECACHE_URLS = ["/","/static/assets/index-Cq5nlxoW.css","/static/assets/Dashboard-RzFJiMaa.css","/static/assets/Import-mLKOlM2W.css","/static/assets/Register-CdT2fQzv.css","/static/assets/LogPanel-CJrJB9VU.css","/static/assets/Registered-CthDsOI3.css","/static/assets/StatusDot-r9qJQ3Wo.css","/static/assets/MailConfig-BwmBdKm5.css","/static/assets/FooterToolbar-BIoCsyrv.css","/static/assets/Help-CEL4Wlvq.css","/static/assets/About-Blnlyl9_.css","/static/assets/index-DCo9thIJ.js","/static/assets/Dashboard-CbbGtJL2.js","/static/assets/Import-DaTnk2b6.js","/static/assets/InvitePool-CukLwqwW.js","/static/assets/Register-BSLbY70L.js","/static/assets/AutoLoop-CVjk96HB.js","/static/assets/status-DDzNKEVS.js","/static/assets/LogPanel-yQ1LeQoc.js","/static/assets/index-BOAzrrOb.js","/static/assets/ProxyPool-IqI74dZZ.js","/static/assets/index-l3J3motf.js","/static/assets/Pool-CFRQYe8Y.js","/static/assets/Registered-CGmj3ifM.js","/static/assets/index-B4p1X5uM.js","/static/assets/ProxySelect-BOGsrRpP.js","/static/assets/form-Da153eJP.js","/static/assets/proxy-CFMDmLh7.js","/static/assets/usePaginatedList-C79Zzq6H.js","/static/assets/index-obCx9GzX.js","/static/assets/useConfirm-BBu_viay.js","/static/assets/Runs-C-7hTwFG.js","/static/assets/time-Cal1EvLy.js","/static/assets/index-D8f7S5Hu.js","/static/assets/StatusDot-ChlPIuc_.js","/static/assets/index-D1bYXjDX.js","/static/assets/index-BL19H5Fz.js","/static/assets/MailConfig-BvFtM3dk.js","/static/assets/index-BRjUIjDF.js","/static/assets/omit-TwzXnDLQ.js","/static/assets/TwoFactorConfig-B9tV2bNA.js","/static/assets/index-CmyxhYwB.js","/static/assets/validator-D-0mBjrk.js","/static/assets/FooterToolbar-CTQtLKF9.js","/static/assets/settings-ByVA75lI.js","/static/assets/index-b678qekZ.js","/static/assets/directive-DcyyhdA2.js","/static/assets/_baseClone-B7VqTDPE.js","/static/assets/index-DtwPF6n_.js","/static/assets/Help-pQcMDsf4.js","/static/assets/clipboard-ZrsGD3jP.js","/static/assets/index-BE_rQt0L.js","/static/assets/index-BTCdrgaO.js","/static/assets/index-C9dVRvSV.js","/static/assets/About-C4T2cXIW.js","/static/manifest.webmanifest","/static/icons/muse-reg.svg"]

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

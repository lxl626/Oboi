package com.oboi.anime.ui

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Bitmap
import android.os.Handler
import android.os.Looper
import android.view.View
import android.view.ViewGroup
import android.webkit.JavascriptInterface
import android.webkit.WebResourceRequest
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.webkit.WebViewCompat
import androidx.webkit.WebViewFeature
import com.oboi.anime.util.MediaUtil
import java.util.concurrent.atomic.AtomicBoolean

class VideoSniffer(
    private val context: Context,
    private val attachParent: ViewGroup,
    private val onSniffed: (url: String, method: String, body: String?, pageUrl: String, userAgent: String) -> Unit,
    private val onPageUrl: (String) -> Unit = {},
) {
    private val mainHandler = Handler(Looper.getMainLooper())
    private var webView: WebView? = null
    private val done = AtomicBoolean(false)
    private var pageUrl: String = ""
    private var webUserAgent: String = ""

    @SuppressLint("SetJavaScriptEnabled")
    fun start(url: String, userAgent: String?, referer: String?) {
        stop()
        done.set(false)
        pageUrl = url
        val wv = WebView(context)
        webView = wv
        wv.settings.apply {
            javaScriptEnabled = true
            domStorageEnabled = true
            databaseEnabled = true
            mediaPlaybackRequiresUserGesture = false
            mixedContentMode = WebSettings.MIXED_CONTENT_COMPATIBILITY_MODE
            cacheMode = WebSettings.LOAD_DEFAULT
            loadsImagesAutomatically = false
            blockNetworkImage = true
            if (!userAgent.isNullOrBlank()) userAgentString = userAgent
        }
        webUserAgent = wv.settings.userAgentString.orEmpty()
        wv.addJavascriptInterface(Bridge(), "OboiBridge")
        wv.webViewClient = object : WebViewClient() {
            override fun onPageStarted(view: WebView, url: String, favicon: Bitmap?) {
                if (url.startsWith("http")) {
                    pageUrl = url
                    onPageUrl(url)
                }
            }

            override fun onPageFinished(view: WebView, url: String) {
                if (url.startsWith("http")) {
                    runCatching { view.evaluateJavascript(SNIFF_JS, null) }
                }
            }

            override fun shouldOverrideUrlLoading(view: WebView, request: WebResourceRequest): Boolean = false
        }
        runCatching {
            if (WebViewFeature.isFeatureSupported(WebViewFeature.DOCUMENT_START_SCRIPT)) {
                WebViewCompat.addDocumentStartJavaScript(wv, SNIFF_JS, setOf("*"))
            }
        }
        wv.visibility = View.INVISIBLE
        runCatching { attachParent.addView(wv, ViewGroup.LayoutParams(1, 1)) }
        val headers = if (!referer.isNullOrBlank()) mapOf("Referer" to referer) else emptyMap()
        wv.loadUrl(url, headers)
    }

    private inner class Bridge {
        @JavascriptInterface
        fun found(url: String?, method: String?, body: String?) {
            if (url.isNullOrBlank()) return
            if (!done.compareAndSet(false, true)) return
            val urlCopy = url
            val methodCopy = (method ?: "GET").uppercase()
            val bodyCopy = body
            mainHandler.post { deliver(urlCopy, methodCopy, bodyCopy) }
        }
    }

    private fun deliver(url: String, method: String, body: String?) {
        val decoded = MediaUtil.decodeVideoSource(url)
        val page = pageUrl
        val ua = webUserAgent
        stop()
        onSniffed(decoded, method, body, page, ua)
    }

    fun stop() {
        val wv = webView ?: return
        webView = null
        done.set(true)
        mainHandler.post {
            runCatching { wv.stopLoading() }
            runCatching { (wv.parent as? ViewGroup)?.removeView(wv) }
            runCatching { wv.destroy() }
        }
    }

    companion object {
        val SNIFF_JS = """
(function(){
  if (window.__oboiHooked) return; window.__oboiHooked = true;
  function report(u, m, b){
    try {
      if (!u) return;
      var s = String(u);
      if (s.indexOf('blob:') === 0 || s.indexOf('data:') === 0) return;
      if (s.indexOf('googleads') >= 0 || s.indexOf('googlesyndication') >= 0) return;
      if (s.indexOf('http') !== 0 && s.indexOf('//') !== 0) return;
      if (s.indexOf('//') === 0) s = 'https:' + s;
      window.OboiBridge.found(s, m || 'GET', b || null);
    } catch(e) {}
  }
  function isPlaylist(t){
    return typeof t === 'string' && t.replace(/^\s+/, '').indexOf('#EXTM3U') === 0;
  }
  var _fetch = window.fetch;
  if (_fetch) {
    window.fetch = function(input, init){
      var url = (typeof input === 'string') ? input : ((input && input.url) || '');
      var method = ((init && init.method) || (input && input.method) || 'GET');
      var p = _fetch.apply(this, arguments);
      try {
        p.then(function(resp){
          try {
            var ct = (resp.headers && resp.headers.get('content-type')) || '';
            var ru = resp.url || url;
            if (/mpegurl/i.test(ct) || /\.m3u8(\?|$)/i.test(ru)) {
              resp.clone().text().then(function(t){ report(ru, method, isPlaylist(t) ? t : null); });
            }
          } catch(e) {}
        });
      } catch(e) {}
      return p;
    };
  }
  var _open = XMLHttpRequest.prototype.open;
  XMLHttpRequest.prototype.open = function(method, url){
    try {
      this.__oboiUrl = url;
      this.__oboiMethod = method;
      this.addEventListener('load', function(){
        try {
          var t = this.responseText;
          if (isPlaylist(t)) { report(this.responseURL || this.__oboiUrl, this.__oboiMethod, t); return; }
        } catch(e) {}
        try {
          var ru = this.responseURL || '';
          if (/mpegurl/i.test(this.getResponseHeader('content-type') || '') || /\.m3u8(\?|$)/i.test(ru)) {
            report(ru || this.__oboiUrl, this.__oboiMethod, null);
          }
        } catch(e) {}
      });
    } catch(e) {}
    return _open.apply(this, arguments);
  };
  function scan(){
    try {
      var els = document.querySelectorAll('video, video source');
      for (var i = 0; i < els.length; i++) {
        var s = els[i].currentSrc || els[i].src || els[i].getAttribute('src');
        if (s && s.indexOf('http') === 0) { report(s, 'GET', null); return; }
      }
      var html = document.documentElement ? document.documentElement.innerHTML : '';
      var re = /(https?:\/\/[^\s"'<>\\]+?\.(?:m3u8|mp4)(?:\?[^\s"'<>\\]*)?)/ig;
      var m = re.exec(html);
      if (m) { report(m[1], 'GET', null); return; }
      if (window.performance && performance.getEntriesByType) {
        var es = performance.getEntriesByType('resource') || [];
        for (var j = 0; j < es.length; j++) {
          var u = es[j].name || '';
          if (/\.(m3u8|mp4)(\?|$)/i.test(u)) { report(u, 'GET', null); return; }
        }
      }
    } catch(e) {}
  }
  var ticks = 0;
  var iv = setInterval(function(){ scan(); if (++ticks > 150) clearInterval(iv); }, 600);
  try { new MutationObserver(function(){ scan(); }).observe(document.documentElement || document, { childList: true, subtree: true }); } catch(e) {}
  if (document.readyState === 'loading') { document.addEventListener('DOMContentLoaded', scan); } else { scan(); }
  window.addEventListener('load', scan);
})();
        """.trimIndent()
    }
}

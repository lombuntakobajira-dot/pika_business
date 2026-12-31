package com.pikabusiness.app;

import android.app.Activity;
import android.app.DownloadManager;
import android.content.ActivityNotFoundException;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.net.Uri;
import android.os.Bundle;
import android.os.Environment;
import android.webkit.CookieManager;
import android.webkit.DownloadListener;
import android.webkit.JavascriptInterface;
import android.webkit.URLUtil;
import android.webkit.ValueCallback;
import android.webkit.WebChromeClient;
import android.webkit.WebResourceError;
import android.webkit.WebResourceRequest;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.Toast;

public class MainActivity extends Activity {
    private WebView webView;
    private ValueCallback<Uri[]> filePathCallback;
    private static final int FILE_CHOOSER_REQUEST_CODE = 1001;
    private static final String START_URL = "http://pika-investi.atwebpages.com/connexion.php";
    private static final String PREFS_NAME = "pika_theme_prefs";
    private static final String KEY_THEME = "pika_theme_mode"; // original | noir | jaune

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        webView = new WebView(this);
        setContentView(webView);

        WebSettings settings = webView.getSettings();
        settings.setJavaScriptEnabled(true);
        settings.setDomStorageEnabled(true);
        settings.setDatabaseEnabled(true);
        settings.setUseWideViewPort(true);
        settings.setLoadWithOverviewMode(true);
        settings.setAllowFileAccess(true);
        settings.setAllowContentAccess(true);
        settings.setMixedContentMode(WebSettings.MIXED_CONTENT_ALWAYS_ALLOW);

        CookieManager cookieManager = CookieManager.getInstance();
        cookieManager.setAcceptCookie(true);
        cookieManager.setAcceptThirdPartyCookies(webView, true);

        webView.addJavascriptInterface(new ThemeBridge(), "PikaAndroidTheme");

        webView.setWebViewClient(new WebViewClient() {
            @Override
            public boolean shouldOverrideUrlLoading(WebView view, WebResourceRequest request) {
                return handleUrl(request.getUrl().toString());
            }

            @Override
            public boolean shouldOverrideUrlLoading(WebView view, String url) {
                return handleUrl(url);
            }

            private boolean handleUrl(String url) {
                if (url.startsWith("http://") || url.startsWith("https://")) {
                    if (url.contains("wa.me") || url.contains("whatsapp.com")) {
                        openExternal(url);
                        return true;
                    }
                    return false;
                }
                openExternal(url);
                return true;
            }

            private void openExternal(String url) {
                try {
                    Intent intent = new Intent(Intent.ACTION_VIEW, Uri.parse(url));
                    startActivity(intent);
                } catch (ActivityNotFoundException e) {
                    Toast.makeText(MainActivity.this, "Application introuvable.", Toast.LENGTH_SHORT).show();
                }
            }

            @Override
            public void onPageFinished(WebView view, String url) {
                super.onPageFinished(view, url);
                CookieManager.getInstance().flush();
                injecterThemeEtBoutonConditionnel(lireTheme(), url);
            }

            @Override
            public void onReceivedError(WebView view, WebResourceRequest request, WebResourceError error) {
                super.onReceivedError(view, request, error);
                if (request.isForMainFrame()) {
                    String html = "<html><body style='background:#000;color:#fff;font-family:sans-serif;text-align:center;padding:40px;'>"
                        + "<h2 style='color:#2ecc71;'>Connexion interrompue</h2>"
                        + "<p>Vérifiez votre connexion internet puis réessayez.</p>"
                        + "<button onclick='location.reload()' style='padding:12px 24px;background:#27ae60;color:#fff;border:none;border-radius:10px;font-size:16px;'>Réessayer</button>"
                        + "</body></html>";
                    view.loadDataWithBaseURL(START_URL, html, "text/html", "UTF-8", null);
                }
            }
        });

        webView.setWebChromeClient(new WebChromeClient() {
            @Override
            public boolean onShowFileChooser(WebView view,
                                            ValueCallback<Uri[]> callback,
                                            FileChooserParams fileChooserParams) {
                if (filePathCallback != null) {
                    filePathCallback.onReceiveValue(null);
                }
                filePathCallback = callback;

                Intent intent = fileChooserParams.createIntent();
                intent.addCategory(Intent.CATEGORY_OPENABLE);
                intent.setType("image/*");

                try {
                    startActivityForResult(
                        Intent.createChooser(intent, "Choisir une capture"),
                        FILE_CHOOSER_REQUEST_CODE
                    );
                } catch (ActivityNotFoundException e) {
                    filePathCallback = null;
                    Toast.makeText(MainActivity.this, "Aucune galerie disponible.", Toast.LENGTH_SHORT).show();
                    return false;
                }
                return true;
            }
        });

        webView.setDownloadListener(new DownloadListener() {
            @Override
            public void onDownloadStart(String url, String userAgent,
                                        String contentDisposition, String mimeType,
                                        long contentLength) {
                try {
                    String fileName = URLUtil.guessFileName(url, contentDisposition, mimeType);
                    DownloadManager.Request request = new DownloadManager.Request(Uri.parse(url));
                    request.setMimeType(mimeType);
                    String cookies = CookieManager.getInstance().getCookie(url);
                    if (cookies != null) {
                        request.addRequestHeader("cookie", cookies);
                    }
                    request.addRequestHeader("User-Agent", userAgent);
                    request.setNotificationVisibility(
                        DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED
                    );
                    request.setDestinationInExternalPublicDir(Environment.DIRECTORY_DOWNLOADS, fileName);
                    DownloadManager dm = (DownloadManager) getSystemService(Context.DOWNLOAD_SERVICE);
                    if (dm != null) {
                        dm.enqueue(request);
                        Toast.makeText(MainActivity.this, "Téléchargement : " + fileName, Toast.LENGTH_SHORT).show();
                    }
                } catch (Exception e) {
                    Toast.makeText(MainActivity.this, "Erreur de téléchargement.", Toast.LENGTH_SHORT).show();
                }
            }
        });

        webView.loadUrl(START_URL);
    }

    private String lireTheme() {
        return getSharedPreferences(PREFS_NAME, MODE_PRIVATE).getString(KEY_THEME, "original");
    }

    private void sauvegarderTheme(String mode) {
        getSharedPreferences(PREFS_NAME, MODE_PRIVATE).edit().putString(KEY_THEME, mode).apply();
    }

    private void injecterThemeEtBoutonConditionnel(String modeActuel, String currentUrl) {
        String safeUrl = currentUrl == null ? "" : currentUrl.toLowerCase();
        boolean showButton = safeUrl.contains("dashboard.php") || safeUrl.contains("connexion.php");
        boolean isDashboard = safeUrl.contains("dashboard.php");

        String js = "(function(){"
            + "var mode='" + modeActuel + "';"
            + "var showBtn=" + (showButton ? "true" : "false") + ";"
            + "var isDash=" + (isDashboard ? "true" : "false") + ";"

            + "function applyTheme(m){"
            + "  var st=document.getElementById('pika_theme_style');"
            + "  if(!st){st=document.createElement('style');st.id='pika_theme_style';document.head.appendChild(st);}"
            + "  var ov=document.getElementById('pika_eye_overlay');"
            + "  if(!ov){"
            + "    ov=document.createElement('div');"
            + "    ov.id='pika_eye_overlay';"
            + "    ov.style.cssText='position:fixed;inset:0;pointer-events:none;z-index:20;transition:background 0.2s ease;';"
            + "    document.body.appendChild(ov);"
            + "  }"
            + "  if(m==='noir'){"
            + "    st.textContent='html,body{background:#000000!important;color:#ffffff!important;} "
            + "      .card,.box,.panel,[class*=\"card\"],[class*=\"box\"],nav,footer,header{background:#050505!important;border-color:#18181b!important;}';"
            + "    ov.style.background='rgba(0,0,0,0.45)';"
            + "    ov.style.mixBlendMode='multiply';"
            + "  }else if(m==='jaune'){"
            + "    st.textContent='html,body{background:#141005!important;color:#fef3c7!important;} "
            + "      .card,.box,.panel,[class*=\"card\"],[class*=\"box\"],nav,footer,header{background:#1c1607!important;border-color:#78350f!important;}';"
            + "    ov.style.background='rgba(245,158,11,0.24)';"
            + "    ov.style.mixBlendMode='screen';"
            + "  }else{"
            + "    st.textContent='';"
            + "    ov.style.background='transparent';"
            + "    ov.style.mixBlendMode='normal';"
            + "  }"
            + "}"

            + "function findChefBadge(){"
            + "  var all=document.querySelectorAll('a,button,div,span');"
            + "  for(var i=0;i<all.length;i++){"
            + "    var t=(all[i].textContent||'').trim();"
            + "    if(t.indexOf('Chef')!==-1 && all[i].offsetHeight>0 && all[i].offsetHeight<95){"
            + "      return all[i];"
            + "    }"
            + "  }"
            + "  return null;"
            + "}"

            + "function removeButton(){"
            + "  var w=document.getElementById('pika_moon_wrap');"
            + "  var m=document.getElementById('pika_moon_menu');"
            + "  if(w && w.parentNode) w.parentNode.removeChild(w);"
            + "  if(m && m.parentNode) m.parentNode.removeChild(m);"
            + "}"

            + "function mountButton(){"
            + "  removeButton();"
            + "  if(!showBtn) return;"
            + "  var wrap=document.createElement('div');"
            + "  wrap.id='pika_moon_wrap';"
            + "  var menu=document.createElement('div');"
            + "  menu.id='pika_moon_menu';"
            + "  menu.style.cssText='display:none;position:fixed;min-width:128px;background:#09090b;border:1px solid #3f3f46;border-radius:12px;padding:6px;box-shadow:0 12px 28px rgba(0,0,0,0.8);z-index:2147483647;';"

            + "  var btn=document.createElement('button');"
            + "  btn.type='button';"
            + "  btn.innerHTML='&#127769; Couleur';"
            + "  btn.style.cssText='background:rgba(10,10,10,0.94);color:#fef08a;border:1px solid rgba(254,240,138,0.5);border-radius:999px;padding:6px 12px;font-size:11px;font-weight:700;cursor:pointer;white-space:nowrap;box-shadow:0 4px 14px rgba(0,0,0,0.55);';"

            + "  function addOpt(label,val){"
            + "    var b=document.createElement('button');"
            + "    b.type='button';"
            + "    b.textContent=label;"
            + "    b.style.cssText='display:block;width:100%;text-align:left;background:transparent;color:#fff;border:0;padding:9px 12px;border-radius:8px;font-size:13px;cursor:pointer;';"
            + "    b.onclick=function(e){e.stopPropagation();applyTheme(val);menu.style.display='none';if(window.PikaAndroidTheme){PikaAndroidTheme.setTheme(val);}};"
            + "    menu.appendChild(b);"
            + "  }"
            + "  addOpt('Noir','noir');"
            + "  addOpt('Jaune','jaune');"
            + "  addOpt('Original','original');"

            + "  var chef=isDash ? findChefBadge() : null;"
            + "  if(isDash && !chef){"
            + "    wrap.style.cssText='position:fixed;top:16px;right:14px;z-index:15;';"
            + "    menu.style.top='54px';menu.style.right='14px';"
            + "    wrap.appendChild(btn);"
            + "    document.body.appendChild(wrap);"
            + "  }else if(isDash && chef){"
            + "    var r=chef.getBoundingClientRect();"
            + "    var topY=Math.round(r.bottom + 8);"
            + "    var rightX=Math.max(14, Math.round(window.innerWidth - r.right));"
            + "    wrap.style.cssText='position:fixed;top:'+topY+'px;right:'+rightX+'px;z-index:15;';"
            + "    menu.style.top=(topY+38)+'px';menu.style.right=rightX+'px';"
            + "    wrap.appendChild(btn);"
            + "    document.body.appendChild(wrap);"
            + "  }else{"
            + "    wrap.style.cssText='position:fixed;top:16px;right:14px;z-index:15;';"
            + "    menu.style.top='54px';menu.style.right='14px';"
            + "    wrap.appendChild(btn);"
            + "    document.body.appendChild(wrap);"
            + "  }"

            + "  btn.onclick=function(e){e.stopPropagation();menu.style.display=(menu.style.display==='block'?'none':'block');};"
            + "  document.addEventListener('click',function(){menu.style.display='none';});"
            + "  document.body.appendChild(menu);"
            + "}"

            + "applyTheme(mode);"
            + "mountButton();"

            + "if(!window.__pikaThemeObserver){"
            + "  window.__pikaThemeObserver=new MutationObserver(function(){"
            + "    if(!document.getElementById('pika_eye_overlay')) applyTheme(mode);"
            + "  });"
            + "  window.__pikaThemeObserver.observe(document.documentElement,{childList:true,subtree:true});"
            + "}"
            + "})();";

        webView.evaluateJavascript(js, null);
    }

    private class ThemeBridge {
        @JavascriptInterface
        public void setTheme(final String mode) {
            runOnUiThread(() -> {
                sauvegarderTheme(mode);
                String label = "noir".equals(mode) ? "Noir" : ("jaune".equals(mode) ? "Jaune" : "Original");
                Toast.makeText(MainActivity.this, label, Toast.LENGTH_SHORT).show();
            });
        }
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (requestCode == FILE_CHOOSER_REQUEST_CODE) {
            if (filePathCallback == null) return;
            Uri[] results = null;
            if (resultCode == RESULT_OK && data != null) {
                if (data.getClipData() != null) {
                    int count = data.getClipData().getItemCount();
                    results = new Uri[count];
                    for (int i = 0; i < count; i++) {
                        results[i] = data.getClipData().getItemAt(i).getUri();
                    }
                } else if (data.getData() != null) {
                    results = new Uri[]{data.getData()};
                }
            }
            filePathCallback.onReceiveValue(results);
            filePathCallback = null;
        }
    }

    @Override
    protected void onPause() {
        super.onPause();
        CookieManager.getInstance().flush();
    }

    @Override
    protected void onDestroy() {
        if (webView != null) {
            webView.destroy();
            webView = null;
        }
        super.onDestroy();
    }

    @Override
    public void onBackPressed() {
        if (webView != null && webView.canGoBack()) {
            webView.goBack();
        } else {
            super.onBackPressed();
        }
    }
}

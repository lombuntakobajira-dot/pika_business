package com.pikabusiness.app;

import android.app.Activity;
import android.app.DownloadManager;
import android.content.ActivityNotFoundException;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.graphics.Color;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.Bundle;
import android.os.Environment;
import android.view.Gravity;
import android.view.ViewGroup;
import android.webkit.CookieManager;
import android.webkit.DownloadListener;
import android.webkit.URLUtil;
import android.webkit.ValueCallback;
import android.webkit.WebChromeClient;
import android.webkit.WebResourceError;
import android.webkit.WebResourceRequest;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.Toast;

public class MainActivity extends Activity {
    private WebView webView;
    private LinearLayout barButtons;
    private Button btnNoir;
    private Button btnBleu;
    private Button btnAmbre;

    private ValueCallback<Uri[]> filePathCallback;
    private static final int FILE_CHOOSER_REQUEST_CODE = 1001;
    private static final String START_URL = "http://pika-investi.atwebpages.com/connexion.php";
    private static final String PREFS_NAME = "pika_theme_prefs";
    private static final String KEY_MODE = "night_mode";

    private static final int MODE_NOIR = 1;
    private static final int MODE_BLEU = 2;
    private static final int MODE_AMBRE = 3;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setLayoutParams(new ViewGroup.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT,
            ViewGroup.LayoutParams.MATCH_PARENT
        ));
        root.setBackgroundColor(Color.BLACK);

        webView = new WebView(this);
        LinearLayout.LayoutParams webParams = new LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT,
            0,
            1f
        );
        webView.setLayoutParams(webParams);
        root.addView(webView);

        barButtons = new LinearLayout(this);
        barButtons.setOrientation(LinearLayout.HORIZONTAL);
        barButtons.setGravity(Gravity.CENTER);
        barButtons.setPadding(16, 12, 16, 12);
        barButtons.setBackgroundColor(Color.parseColor("#0D0D0D"));

        btnNoir = creerBouton("Nuit Noire", Color.parseColor("#2ECC71"));
        btnBleu = creerBouton("Nuit Bleue", Color.parseColor("#38BDF8"));
        btnAmbre = creerBouton("Nuit Ambrée", Color.parseColor("#F59E0B"));

        btnNoir.setOnClickListener(v -> appliquerModeNuit(MODE_NOIR));
        btnBleu.setOnClickListener(v -> appliquerModeNuit(MODE_BLEU));
        btnAmbre.setOnClickListener(v -> appliquerModeNuit(MODE_AMBRE));

        barButtons.addView(btnNoir);
        barButtons.addView(btnBleu);
        barButtons.addView(btnAmbre);
        root.addView(barButtons);

        setContentView(root);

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
                appliquerModeNuit(lireModeSauvegarde());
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

        appliquerStyleBoutons(lireModeSauvegarde());
        webView.loadUrl(START_URL);
    }

    private Button creerBouton(String texte, int accentColor) {
        Button btn = new Button(this);
        btn.setText(texte);
        btn.setAllCaps(false);
        btn.setTextSize(12f);
        btn.setTextColor(Color.WHITE);
        btn.setSingleLine(true);

        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        params.setMargins(6, 0, 6, 0);
        btn.setLayoutParams(params);

        GradientDrawable bg = new GradientDrawable();
        bg.setCornerRadius(20f);
        bg.setColor(Color.parseColor("#1A1A1A"));
        bg.setStroke(2, accentColor);
        btn.setBackground(bg);

        return btn;
    }

    private int lireModeSauvegarde() {
        SharedPreferences prefs = getSharedPreferences(PREFS_NAME, MODE_PRIVATE);
        return prefs.getInt(KEY_MODE, MODE_NOIR);
    }

    private void enregistrerMode(int mode) {
        getSharedPreferences(PREFS_NAME, MODE_PRIVATE)
            .edit()
            .putInt(KEY_MODE, mode)
            .apply();
    }

    private void appliquerStyleBoutons(int modeActif) {
        styliserBouton(btnNoir, Color.parseColor("#2ECC71"), modeActif == MODE_NOIR);
        styliserBouton(btnBleu, Color.parseColor("#38BDF8"), modeActif == MODE_BLEU);
        styliserBouton(btnAmbre, Color.parseColor("#F59E0B"), modeActif == MODE_AMBRE);
    }

    private void styliserBouton(Button btn, int accent, boolean actif) {
        GradientDrawable bg = new GradientDrawable();
        bg.setCornerRadius(20f);
        bg.setColor(actif ? accent : Color.parseColor("#1A1A1A"));
        bg.setStroke(2, accent);
        btn.setBackground(bg);
        btn.setTextColor(actif ? Color.BLACK : Color.WHITE);
    }

    private void appliquerModeNuit(int mode) {
        enregistrerMode(mode);
        appliquerStyleBoutons(mode);

        String overlayRgba;
        String barBg;
        String label;

        if (mode == MODE_BLEU) {
            overlayRgba = "rgba(15, 55, 110, 0.28)";
            barBg = "#091526";
            label = "Nuit Bleue";
        } else if (mode == MODE_AMBRE) {
            overlayRgba = "rgba(140, 85, 15, 0.26)";
            barBg = "#1B130B";
            label = "Nuit Ambrée";
        } else {
            overlayRgba = "rgba(0, 0, 0, 0.14)";
            barBg = "#0A0A0A";
            label = "Nuit Noire";
        }

        barButtons.setBackgroundColor(Color.parseColor(barBg));
        webView.setBackgroundColor(Color.parseColor(barBg));

        String js = "(function(){"
            + "var id='pika_night_overlay';"
            + "var el=document.getElementById(id);"
            + "if(!el){"
            + "  el=document.createElement('div');"
            + "  el.id=id;"
            + "  el.style.position='fixed';"
            + "  el.style.inset='0';"
            + "  el.style.pointerEvents='none';"
            + "  el.style.zIndex='2147483647';"
            + "  el.style.mixBlendMode='multiply';"
            + "  document.body.appendChild(el);"
            + "}"
            + "el.style.background='" + overlayRgba + "';"
            + "})();";

        if (webView != null) {
            webView.evaluateJavascript(js, null);
        }
        Toast.makeText(this, label + " activée", Toast.LENGTH_SHORT).show();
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

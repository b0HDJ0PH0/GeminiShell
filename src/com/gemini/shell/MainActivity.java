package com.gemini.shell;

import android.Manifest;
import android.app.*;
import android.content.*;
import android.content.pm.PackageManager;
import android.graphics.*;
import android.graphics.drawable.*;
import android.net.Uri;
import android.os.*;
import android.provider.MediaStore;
import android.view.*;
import android.view.inputmethod.InputMethodManager;
import android.webkit.*;
import android.widget.*;
import org.json.*;
import java.io.File;
import java.util.*;

public class MainActivity extends Activity {
    private FrameLayout tabsContainer;
    private LinearLayout dotsBar;
    private ParticlesView particlesView;
    private SharedPreferences prefs;
    private final List<TabItem> tabs = new ArrayList<TabItem>();
    private int activeTabIndex = 0;
    private ValueCallback<Uri[]> filePathCallback;
    private Uri cameraPhotoUri;
    private float touchStartX = 0f, touchStartY = 0f;
    private boolean isSwipingTab = false;
    private boolean hasPausedOnce = false;
    private static final int FILE_CHOOSER_REQ = 202;
    private static final String DEFAULT_URL = getDefaultUrl();
    private static final String DEFAULT_PROMPT = "";
    private static final String DEFAULT_TRANSFER = "Бро на сегодня мы заканчиваем проект и надо все аккуратно сохранить для нового чата и нового тебя, который будет не в курсе происходящего. Сделаем три блока действий так сказать:\n1. Проверим проект на лишний мусор, созданный в процессе работы. Скинь, пожалуйста, код для составления файлового дерева проекта- так будет видно, что за файлы/папки имеются. Ответ пусть выводится в терминал без форматирования, одной строкой, чтобы не занимал много места. Второй командой удалим весь мусор не нужный для продолжения проекта и перейдем ко 2-му блоку.\n2. Создадим три файла: 1 plans- все что мы отложили, хотели, но не сделали, мысли об оптимизации и улучшении проекта, как озвученные мной, так и твои идеи, которые ты мог не озвучить, но которые ты видишь, как профессионал. 2. ai_context- сам знаешь, что это за файл и что туда вносить, от себя попрошу добавить из прошлого ai_context (если он был) перенести сюда актуальную информацию и очень дотошно заполнить этот файл. Так чтобы новый ты продолжил с тем же объёмом информации и нюансами как из текущего чата. Добавляй каждую мелочь- где могут всплыть баги, которые мы уже обошли, что в коде нужно учитывать и так далее. Максимально ответственно подойди, пожалуйста, к этому файлу, чтобы в новом чате мы начали с того же места, где сейчас закончили. 3. project_code содержимое файлов, которые участвуют в проекте (можно дерево проекта), включить все файлы проекта, чтобы новому тебе охватить весь проект разом.\n3. После этого, надо будет залить проект на github, включая apk. Если надо пишем/дополняем Readme.md, скидываем APK с полным описанием, которые сделаны в текущей версии. Обрати внимание- файлы plans, ai_context и project_code я объединил в project_dump* и удалил, поэтому их заливать, естественно, не надо, заливай сразу project_dump*\nДелай каждый блок отдельным сообщением, чтобы выполнять по порядку";

    private static String getDefaultUrl() { return "https://" + "www.google" + ".com/search?udm=50&cs=1"; }

    private static class TabItem {
        String sessionId, url;
        WebView webView;
        TabItem(String id, String u, WebView wv) { sessionId = id; url = u; webView = wv; }
    }

    private static class ParticlesView extends View {
        private static final int MAX_PTS = 80;
        private final Paint dotPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint linePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final float[] px = new float[MAX_PTS], py = new float[MAX_PTS], vx = new float[MAX_PTS], vy = new float[MAX_PTS];
        private boolean inited = false, active = true;
        private int count = 26, baseColor = Color.parseColor("#6366F1"), canvasW = 0, canvasH = 0, lastOrient = 0;
        private float speedMult = 1.0f, linkDistSq = 32000f, dotRadius = 3.2f;

        public ParticlesView(Context c) { super(c); linePaint.setStrokeWidth(1.5f); updatePaints(); }

        public void applyConfig(boolean on, int cnt, int spd, int linkDp, int sizeTenths, int color) {
            this.active = on;
            this.count = Math.max(5, Math.min(MAX_PTS, cnt));
            this.speedMult = Math.max(0.1f, spd / 10f);
            float distPx = linkDp * getResources().getDisplayMetrics().density;
            this.linkDistSq = distPx * distPx;
            this.dotRadius = Math.max(1.0f, sizeTenths / 10f);
            this.baseColor = color;
            updatePaints();
            setVisibility(on ? View.VISIBLE : View.GONE);
            if (on) invalidate();
        }

        private void updatePaints() {
            int r = Color.red(baseColor), g = Color.green(baseColor), b = Color.blue(baseColor);
            dotPaint.setColor(Color.argb(175, Math.min(255, r + 55), Math.min(255, g + 55), Math.min(255, b + 55)));
        }

        private void initPts(int w, int h) {
            Random r = new Random();
            for (int i = 0; i < MAX_PTS; i++) {
                px[i] = r.nextFloat() * w; py[i] = r.nextFloat() * h;
                vx[i] = (r.nextFloat() - 0.5f) * 1.2f; vy[i] = (r.nextFloat() - 0.5f) * 1.2f;
            }
            inited = true;
        }

        @Override
        protected void onDraw(Canvas canvas) {
            if (!active) return;
            int w = getWidth(), h = getHeight();
            if (w <= 0 || h <= 0) return;
            int orient = getResources().getConfiguration().orientation;
            if (orient != lastOrient) { lastOrient = orient; canvasW = w; canvasH = h; inited = false; }
            else { if (w > canvasW) canvasW = w; if (h > canvasH) canvasH = h; }
            if (!inited) initPts(canvasW, canvasH);
            int cr = Color.red(baseColor), cg = Color.green(baseColor), cb = Color.blue(baseColor);
            for (int i = 0; i < count; i++) {
                px[i] += vx[i] * speedMult; py[i] += vy[i] * speedMult;
                if (px[i] < 0) { px[i] = 0; vx[i] *= -1; } else if (px[i] > canvasW) { px[i] = canvasW; vx[i] *= -1; }
                if (py[i] < 0) { py[i] = 0; vy[i] *= -1; } else if (py[i] > canvasH) { py[i] = canvasH; vy[i] *= -1; }
                canvas.drawCircle(px[i], py[i], dotRadius, dotPaint);
                if (linkDistSq > 100f) {
                    for (int j = i + 1; j < count; j++) {
                        float dx = px[i] - px[j], dy = py[i] - py[j], d2 = dx * dx + dy * dy;
                        if (d2 < linkDistSq) {
                            linePaint.setColor(Color.argb((int) (80 * (1f - d2 / linkDistSq)), cr, cg, cb));
                            canvas.drawLine(px[i], py[i], px[j], py[j], linePaint);
                        }
                    }
                }
            }
            postInvalidateOnAnimation();
        }
    }

    private void syncParticlesFromPrefs() {
        if (particlesView == null) return;
        particlesView.applyConfig(
            prefs.getBoolean("particles_on", true),
            prefs.getInt("pt_count", 26),
            prefs.getInt("pt_speed", 10),
            prefs.getInt("pt_link", 65),
            prefs.getInt("pt_size", 32),
            prefs.getInt("pt_color", Color.parseColor("#6366F1"))
        );
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        try { StrictMode.setVmPolicy(new StrictMode.VmPolicy.Builder().build()); } catch (Exception ignored) {}
        try { File oldLog = new File(getFilesDir(), "chats_history.json"); if (oldLog.exists()) oldLog.delete(); } catch (Exception ignored) {}
        Intent svc = new Intent(this, KeepAliveService.class);
        try { getClass().getMethod("startForegroundService", Intent.class).invoke(this, svc); } catch (Exception e) { startService(svc); }
        requestWindowFeature(Window.FEATURE_NO_TITLE);
        getWindow().getDecorView().setBackgroundColor(Color.BLACK);
        if (Build.VERSION.SDK_INT >= 21) {
            getWindow().setStatusBarColor(Color.BLACK);
            getWindow().setNavigationBarColor(Color.BLACK);
        }
        if (Build.VERSION.SDK_INT >= 23) {
            List<String> perms = new ArrayList<String>();
            if (checkSelfPermission(Manifest.permission.WRITE_EXTERNAL_STORAGE) != PackageManager.PERMISSION_GRANTED) perms.add(Manifest.permission.WRITE_EXTERNAL_STORAGE);
            if (checkSelfPermission(Manifest.permission.READ_EXTERNAL_STORAGE) != PackageManager.PERMISSION_GRANTED) perms.add(Manifest.permission.READ_EXTERNAL_STORAGE);
            if (checkSelfPermission(Manifest.permission.CAMERA) != PackageManager.PERMISSION_GRANTED) perms.add(Manifest.permission.CAMERA);
            if (!perms.isEmpty()) requestPermissions(perms.toArray(new String[0]), 101);
        }
        prefs = getSharedPreferences("GeminiShellPrefs", MODE_PRIVATE);
        if (!prefs.getBoolean("migrated_v04", false)) { prefs.edit().putString("custom_prompt", "").putString("transfer_prompt", DEFAULT_TRANSFER).putBoolean("migrated_v04", true).apply(); }
        FrameLayout root = new FrameLayout(this);
        root.setBackgroundColor(Color.BLACK);
        particlesView = new ParticlesView(this);
        syncParticlesFromPrefs();
        root.addView(particlesView, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        tabsContainer = new FrameLayout(this);
        tabsContainer.setBackgroundColor(Color.TRANSPARENT);
        root.addView(tabsContainer, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        dotsBar = new LinearLayout(this);
        dotsBar.setOrientation(LinearLayout.HORIZONTAL);
        dotsBar.setGravity(Gravity.CENTER);
        dotsBar.setPadding(dp(10), dp(5), dp(10), dp(5));
        GradientDrawable barBg = new GradientDrawable();
        barBg.setColor(Color.parseColor("#CC0A0A0D"));
        barBg.setCornerRadius(dp(14));
        barBg.setStroke(1, Color.parseColor("#26262C"));
        dotsBar.setBackground(barBg);
        FrameLayout.LayoutParams dotsLp = new FrameLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        dotsLp.gravity = Gravity.TOP | Gravity.CENTER_HORIZONTAL;
        dotsLp.topMargin = dp(6);
        root.addView(dotsBar, dotsLp);
        setContentView(root);
        restoreTabs();
    }

    private int dp(int v) { return Math.round(v * getResources().getDisplayMetrics().density); }

    private WebView getActiveWebView() {
        if (tabs.isEmpty()) return null;
        if (activeTabIndex < 0 || activeTabIndex >= tabs.size()) activeTabIndex = 0;
        return tabs.get(activeTabIndex).webView;
    }

    private void restoreTabs() {
        String raw = prefs.getString("saved_tabs_json", "");
        int savedIdx = prefs.getInt("active_tab_index", 0);
        boolean loaded = false;
        if (raw != null && raw.length() > 5) {
            try {
                JSONArray arr = new JSONArray(raw);
                for (int i = 0; i < arr.length(); i++) {
                    JSONObject o = arr.getJSONObject(i);
                    addNewTab(o.optString("id", String.valueOf(System.currentTimeMillis() + i)), o.optString("url", getStartUrl()), false);
                }
                loaded = !tabs.isEmpty();
            } catch (Exception ignored) {}
        }
        if (!loaded) { addNewTab(String.valueOf(System.currentTimeMillis()), getStartUrl(), false); savedIdx = 0; }
        if (savedIdx < 0 || savedIdx >= tabs.size()) savedIdx = 0;
        switchToTab(savedIdx, 0, false);
    }

    private String getStartUrl() {
        String url = prefs.getString("start_url", DEFAULT_URL);
        if (url == null || url.trim().length() < 8) url = DEFAULT_URL;
        if (!url.contains("cs=1")) url += (url.contains("?") ? "&" : "?") + "cs=1";
        return url;
    }

    private void persistTabs() {
        try {
            JSONArray arr = new JSONArray();
            for (int i = 0; i < tabs.size(); i++) {
                TabItem t = tabs.get(i);
                JSONObject o = new JSONObject();
                o.put("id", t.sessionId); o.put("url", t.url);
                arr.put(o);
            }
            prefs.edit().putString("saved_tabs_json", arr.toString()).putInt("active_tab_index", activeTabIndex).apply();
        } catch (Exception ignored) {}
    }

    private void applyWebBg(WebView wv) {
        if (wv == null) return;
        wv.setBackgroundColor(prefs.getBoolean("particles_on", true) ? Color.TRANSPARENT : Color.BLACK);
    }

    private void addNewTab(String sessionId, String url, boolean switchToIt) {
        final WebView wv = new WebView(this);
        applyWebBg(wv);
        wv.setVisibility(View.GONE);
        WebSettings s = wv.getSettings();
        s.setJavaScriptEnabled(true); s.setDomStorageEnabled(true); s.setDatabaseEnabled(true);
        s.setAllowFileAccess(true); s.setAllowContentAccess(true); s.setCacheMode(WebSettings.LOAD_DEFAULT);
        s.setUseWideViewPort(true); s.setLoadWithOverviewMode(true);
        s.setUserAgentString("Mozilla/5.0 (Linux; Android 10; K) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/124.0.0.0 Mobile Safari/537.36");
        CookieManager cm = CookieManager.getInstance();
        cm.setAcceptCookie(true); cm.setAcceptThirdPartyCookies(wv, true);
        cm.setCookie("https://" + "google" + ".com", "PREF=f6=400; path=/; domain=.google.com");
        wv.setLayerType(View.LAYER_TYPE_HARDWARE, null);
        final TabItem tab = new TabItem(sessionId, url, wv);
        wv.addJavascriptInterface(new WebAppInterface(this, tab), "AndroidBridge");
        wv.setOnLongClickListener(new View.OnLongClickListener() {
            @Override
            public boolean onLongClick(View v) {
                int w = getResources().getDisplayMetrics().widthPixels;
                int h = getResources().getDisplayMetrics().heightPixels;
                if (touchStartX >= (w - dp(76)) && touchStartY > (h * 0.28f) && touchStartY < (h * 0.62f)) {
                    Toast.makeText(MainActivity.this, "DOM in 3 sec - tap +!", Toast.LENGTH_SHORT).show();
                    wv.postDelayed(new Runnable() {
                        @Override
                        public void run() {
                            String dumpJs = "(function(){try{var nl=String.fromCharCode(10);var ta=document.querySelector(\"textarea,[contenteditable=true]\");var r=ta;for(var i=0;i<6&&r&&r.parentElement&&r.parentElement!==document.body;i++)r=r.parentElement;var dump=\"=== INPUT ===\"+nl+(r?r.outerHTML:\"none\");var mcs=document.querySelectorAll(\"[data-container-id=main-col]\");var lastMc=mcs.length?mcs[mcs.length-1]:null;var mb=lastMc;for(var j=0;j<4&&mb&&mb.parentElement&&mb.parentElement!==document.body;j++)mb=mb.parentElement;var actRow=\"none\";if(lastMc){var pEl=lastMc.parentElement;for(var k=0;k<4&&pEl;k++){if(pEl.querySelectorAll(\"button,[role=button]\").length>=2){actRow=pEl.outerHTML.slice(-3500);break;}pEl=pEl.parentElement;}}dump+=nl+\"=== ANSWER_BTNS ===\"+nl+actRow;var menus=document.querySelectorAll(\"[role=menu],[role=dialog],[aria-modal=true]\");var md=\"\";menus.forEach(function(m){if(m.offsetHeight>40)md+=m.outerHTML.slice(0,4000)+nl;});dump+=nl+\"=== MENU ===\"+nl+(md||\"none\");AndroidBridge.copyDebug(dump);}catch(err){AndroidBridge.copyDebug(\"ERR:\"+err);}})();";
                            wv.evaluateJavascript(dumpJs, null);
                        }
                    }, 3000);
                    return true;
                }
                return false;
            }
        });
        wv.setWebChromeClient(new WebChromeClient() {
            @Override
            public void onPermissionRequest(final PermissionRequest request) {
                runOnUiThread(new Runnable() { @Override public void run() { try { request.grant(request.getResources()); } catch (Exception ignored) {} } });
            }
            @Override
            public boolean onShowFileChooser(WebView view, ValueCallback<Uri[]> callback, FileChooserParams params) {
                if (filePathCallback != null) filePathCallback.onReceiveValue(null);
                filePathCallback = callback;
                List<Intent> extraIntents = new ArrayList<Intent>();
                Intent takePic = new Intent(MediaStore.ACTION_IMAGE_CAPTURE);
                if (takePic.resolveActivity(getPackageManager()) != null) {
                    try {
                        File photoFile = new File(getExternalCacheDir(), "cam_" + System.currentTimeMillis() + ".jpg");
                        cameraPhotoUri = Uri.fromFile(photoFile);
                        takePic.putExtra(MediaStore.EXTRA_OUTPUT, cameraPhotoUri);
                        extraIntents.add(takePic);
                    } catch (Exception ignored) {}
                }
                Intent pickImg = new Intent(Intent.ACTION_PICK, MediaStore.Images.Media.EXTERNAL_CONTENT_URI);
                pickImg.setType("image/*");
                if (pickImg.resolveActivity(getPackageManager()) != null) extraIntents.add(pickImg);
                Intent getIntent = new Intent(Intent.ACTION_GET_CONTENT);
                getIntent.addCategory(Intent.CATEGORY_OPENABLE);
                getIntent.setType("*/*");
                getIntent.putExtra(Intent.EXTRA_ALLOW_MULTIPLE, true);
                Intent chooser = Intent.createChooser(getIntent, "Выберите файл, галерею или камеру");
                if (!extraIntents.isEmpty()) chooser.putExtra(Intent.EXTRA_INITIAL_INTENTS, extraIntents.toArray(new Intent[0]));
                try { startActivityForResult(chooser, FILE_CHOOSER_REQ); }
                catch (Exception e) { filePathCallback = null; Toast.makeText(MainActivity.this, "Ошибка открытия файлов", Toast.LENGTH_SHORT).show(); return false; }
                return true;
            }
        });
        wv.setWebViewClient(new WebViewClient() {
            @Override public void onPageStarted(WebView v, String u, Bitmap f) { super.onPageStarted(v, u, f); updateTabUrl(tab, u); injectPanel(wv); }
            @Override public void onPageFinished(WebView v, String u) {
                super.onPageFinished(v, u); updateTabUrl(tab, u); injectPanel(wv);
                if (getActiveWebView() == wv) {
                    if (wv.getVisibility() != View.VISIBLE) {
                        wv.setAlpha(0f); wv.setVisibility(View.VISIBLE);
                        wv.postDelayed(new Runnable() { @Override public void run() { injectPanel(wv); wv.animate().alpha(1f).setDuration(180).start(); } }, 200);
                    } else if (wv.getAlpha() < 0.95f) { wv.animate().alpha(1f).setDuration(160).start(); }
                }
            }
            @Override public void doUpdateVisitedHistory(WebView v, String u, boolean r) { super.doUpdateVisitedHistory(v, u, r); updateTabUrl(tab, u); injectPanel(wv); }
        });
        tabs.add(tab);
        tabsContainer.addView(wv, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        wv.loadUrl(url);
        if (switchToIt) switchToTab(tabs.size() - 1, 1, true); else updateDotsIndicator(false);
        persistTabs();
    }

    private void updateTabUrl(TabItem tab, String u) {
        if (u != null && u.contains("google.") && (u.contains("udm=50") || u.contains("q=") || u.contains("ei="))) { tab.url = u; persistTabs(); }
    }

    private void switchToTab(int newIdx, int dir, boolean animate) {
        if (tabs.isEmpty()) return;
        int count = tabs.size();
        if (newIdx < 0) newIdx = count - 1;
        if (newIdx >= count) newIdx = 0;
        final WebView prevWv = getActiveWebView();
        activeTabIndex = newIdx;
        final WebView nextWv = getActiveWebView();
        for (int i = 0; i < tabs.size(); i++) {
            WebView w = tabs.get(i).webView; applyWebBg(w);
            if (w != prevWv && w != nextWv) w.setVisibility(View.GONE);
        }
        int width = tabsContainer.getWidth();
        if (width <= 0) width = getResources().getDisplayMetrics().widthPixels;
        if (animate && prevWv != null && nextWv != null && prevWv != nextWv && dir != 0) {
            nextWv.setTranslationX(dir > 0 ? width * 0.25f : -width * 0.25f);
            nextWv.setAlpha(0.3f); nextWv.setVisibility(View.VISIBLE);
            nextWv.animate().translationX(0f).alpha(1f).setDuration(220).start();
            prevWv.animate().translationX(dir > 0 ? -width * 0.25f : width * 0.25f).alpha(0f).setDuration(200).withEndAction(new Runnable() {
                @Override public void run() { prevWv.setVisibility(View.GONE); prevWv.setTranslationX(0f); prevWv.setAlpha(1f); }
            }).start();
        } else if (nextWv != null) {
            if (prevWv != null && prevWv != nextWv) prevWv.setVisibility(View.GONE);
            nextWv.setTranslationX(0f); nextWv.setAlpha(1f); nextWv.setVisibility(View.VISIBLE);
        }
        if (nextWv != null) { nextWv.onResume(); nextWv.invalidate(); injectPanel(nextWv); }
        updateDotsIndicator(animate); persistTabs();
    }

    private void closeCurrentTab() {
        if (tabs.isEmpty()) return;
        TabItem rem = tabs.remove(activeTabIndex);
        if (rem != null && rem.webView != null) { tabsContainer.removeView(rem.webView); rem.webView.destroy(); }
        if (tabs.isEmpty()) {
            addNewTab(String.valueOf(System.currentTimeMillis()), getStartUrl(), false);
            activeTabIndex = 0; switchToTab(0, 0, false);
            Toast.makeText(this, "Открыта новая чистая вкладка", Toast.LENGTH_SHORT).show();
        } else {
            if (activeTabIndex >= tabs.size()) activeTabIndex = tabs.size() - 1;
            switchToTab(activeTabIndex, -1, true);
            Toast.makeText(this, "Вкладка закрыта", Toast.LENGTH_SHORT).show();
        }
        persistTabs();
    }

    private void updateDotsIndicator(boolean animate) {
        dotsBar.removeAllViews();
        for (int i = 0; i < tabs.size(); i++) {
            boolean active = (i == activeTabIndex);
            View dot = new View(this);
            int size = active ? dp(11) : dp(8);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(size, size);
            lp.setMargins(dp(4), 0, dp(4), 0);
            dot.setLayoutParams(lp);
            GradientDrawable gd = new GradientDrawable();
            gd.setShape(GradientDrawable.OVAL);
            if (active) {
                gd.setGradientType(GradientDrawable.RADIAL_GRADIENT);
                gd.setGradientRadius(dp(9)); gd.setGradientCenter(0.35f, 0.30f);
                gd.setColors(new int[]{Color.parseColor("#686875"), Color.parseColor("#18181F")});
                gd.setStroke(dp(1), Color.parseColor("#8E8E9E"));
            } else {
                gd.setColor(Color.parseColor("#0A0A0D"));
                gd.setStroke(dp(1), Color.parseColor("#52525E"));
            }
            dot.setBackground(gd);
            if (active && animate) {
                dot.setScaleX(0.45f); dot.setScaleY(0.45f); dot.setAlpha(0.4f);
                dot.animate().scaleX(1f).scaleY(1f).alpha(1f).setDuration(240).start();
            }
            dotsBar.addView(dot);
        }
    }

    @Override
    public boolean dispatchTouchEvent(MotionEvent ev) {
        int h = getResources().getDisplayMetrics().heightPixels;
        int w = getResources().getDisplayMetrics().widthPixels;
        float y = ev.getRawY(), x = ev.getRawX();
        boolean outsideInputBar = touchStartY < (h - dp(68));
        boolean notRightHandle = touchStartX < (w - dp(40));
        switch (ev.getActionMasked()) {
            case MotionEvent.ACTION_DOWN: touchStartX = x; touchStartY = y; isSwipingTab = false; break;
            case MotionEvent.ACTION_MOVE:
                if (!isSwipingTab && outsideInputBar && notRightHandle) {
                    float dx = x - touchStartX, dy = y - touchStartY;
                    if (Math.abs(dx) > dp(34) && Math.abs(dx) > Math.abs(dy) * 1.8f) isSwipingTab = true;
                }
                break;
            case MotionEvent.ACTION_UP:
                if (isSwipingTab && tabs.size() > 1) {
                    float dx = x - touchStartX;
                    if (dx < -dp(40)) { switchToTab(activeTabIndex + 1, 1, true); isSwipingTab = false; return true; }
                    else if (dx > dp(40)) { switchToTab(activeTabIndex - 1, -1, true); isSwipingTab = false; return true; }
                }
                isSwipingTab = false; break;
        }
        return super.dispatchTouchEvent(ev);
    }

    @Override
    protected void onPause() {
        hasPausedOnce = true;
        WebView wv = getActiveWebView();
        if (wv != null) {
            InputMethodManager imm = (InputMethodManager) getSystemService(Context.INPUT_METHOD_SERVICE);
            if (imm != null) imm.restartInput(wv);
        }
        super.onPause();
    }

    @Override
    protected void onResume() {
        super.onResume();
        syncParticlesFromPrefs();
        final WebView wv = getActiveWebView();
        if (wv != null) {
            wv.onResume(); wv.resumeTimers(); wv.setVisibility(View.VISIBLE); wv.invalidate();
            wv.postDelayed(new Runnable() {
                @Override
                public void run() {
                    wv.scrollBy(0, 1); wv.scrollBy(0, -1); wv.invalidate();
                    if (hasPausedOnce) {
                        InputMethodManager imm = (InputMethodManager) getSystemService(Context.INPUT_METHOD_SERVICE);
                        if (imm != null) imm.restartInput(wv);
                    }
                }
            }, 80);
        }
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        if (requestCode == FILE_CHOOSER_REQ) {
            if (filePathCallback == null) return;
            Uri[] results = null;
            if (resultCode == Activity.RESULT_OK) {
                if (data != null && data.getData() != null) results = new Uri[]{data.getData()};
                else if (data != null && data.getClipData() != null) {
                    int count = data.getClipData().getItemCount();
                    results = new Uri[count];
                    for (int i = 0; i < count; i++) results[i] = data.getClipData().getItemAt(i).getUri();
                } else if (cameraPhotoUri != null) results = new Uri[]{cameraPhotoUri};
            }
            filePathCallback.onReceiveValue(results);
            filePathCallback = null; cameraPhotoUri = null;
        } else { super.onActivityResult(requestCode, resultCode, data); }
    }

                private void injectPanel(WebView targetWv) {
        if (targetWv == null) return;
        applyWebBg(targetWv);
        boolean pOn = prefs.getBoolean("particles_on", true);
        String[] tc = getThemeColors();
        String svgNs = "http://www.w3" + ".org/2000/svg";
        String js = "(function(){window._gsTheme={pOn:" + pOn + ",pBg:'" + tc[0] + "',pBr:'" + tc[1] + "',bBg:'" + tc[2] + "',bBr:'" + tc[3] + "',icCol:'" + tc[4] + "'};" +
            "function apply(){var T=window._gsTheme||{pOn:true,pBg:'#0A0A0E',pBr:'#2A2A35',bBg:'#111116',bBr:'#2A2A35',icCol:'#E2E8F0'};var pOn=T.pOn,pBg=T.pBg,pBr=T.pBr,bBg=T.bBg,bBr=T.bBr,icCol=T.icCol;var h=document.head||document.documentElement;if(h){var st=document.getElementById('gshell-dark');if(!st){st=document.createElement('style');st.id='gshell-dark';h.appendChild(st);}" +
            "var hideTop='header,#searchform,.sfbg,#top_nav,#hdtb,[role=\"navigation\"],[role=\"tablist\"],.zGVn2e,.gb_Jd,span.tFCbEd{display:none!important;height:0!important;overflow:hidden!important;}body{padding-top:26px!important;}';" +
            "var bgCss=pOn?'html,body,main,section,article,#rcnt,#center_col,#cnt,#appbar{background:transparent!important;background-color:transparent!important;}pre,code{background:rgba(15,15,20,0.82)!important;}':'html,body{background:#000000!important;}';" +
            "var inputClean='.umNuof,.nQtEIb,[data-xid=\"NgqJJd\"],.Zze5V,.tHaXU,[data-xid=\"h4gG8\"],.vpw7Fc,button.nQpXxb.PlA8td,[aria-label*=\"микрофон\" i],[aria-label*=\"голос\" i],[aria-label*=\"voice\" i],[aria-label*=\"загрузить изображение\" i],[aria-label*=\"объектив\" i],[aria-label*=\"lens\" i]{display:none!important;opacity:0!important;pointer-events:none!important;}html,body{overflow-y:auto!important;}[data-xid=\"aim-mars-input-plate\"],.AgWCw,.b7ROub,.rJkohe,.xm5Wye,.lUxx6{background:transparent!important;background-color:transparent!important;border:none!important;box-shadow:none!important;}.wYOqBc,.P04Dsb,.fXao5b,.UrrEJe,.UEnp2c,.d4HWzd{display:none!important;background:transparent!important;}#action-menu,#action-menu *,.DymhEe,.f8J3Md,.qK3bcf,.WXsX9e,.allFU,.RjVCgb,.otUuze,.mhCpif{background:'+pBg+'!important;background-color:'+pBg+'!important;color:'+icCol+'!important;border-color:'+pBr+'!important;}.esoFne{background:'+pBg+'!important;border:1px solid '+pBr+'!important;border-radius:24px!important;box-shadow:none!important;}.esoFne .uMMzHc,.tcA7pd .uMMzHc{background:'+bBg+'!important;border:1px solid '+bBr+'!important;color:'+icCol+'!important;}#action-menu-toolbar,.rXmRKe[role=\"menu\"],.ecHJbe{background:'+pBg+'!important;border:1px solid '+pBr+'!important;border-radius:16px!important;}#action-menu-toolbar .nQpXxb.gUmKBb,#action-menu-toolbar .qP3qJc{background:'+bBg+'!important;border:1px solid '+bBr+'!important;border-radius:12px!important;color:'+icCol+'!important;}';" +
            "var msgClean='button[aria-label*=\"Нравится\" i],button[aria-label*=\"Не нравится\" i],button[aria-label*=\"Поделиться\" i],button[aria-label*=\"Экспорт\" i],button[aria-label*=\"Другие\" i],button[aria-label*=\"Ещё\" i],button[aria-label*=\"Дополнительно\" i],button[aria-label*=\"Озвучить\" i],button[aria-label*=\"Good response\" i],button[aria-label*=\"Bad response\" i],button[aria-label*=\"Share\" i],button[aria-label*=\"More\" i],button[aria-label*=\"Listen\" i],[data-container-id=\"main-col\"] button:not([aria-label*=\"копир\" i]):not([aria-label*=\"copy\" i]){display:none!important;}';" +
            "var noAnim='*:not(#gshell-wrap):not(#gshell-wrap *){animation:none!important;transition:none!important;backdrop-filter:none!important;-webkit-backdrop-filter:none!important;}*:not(#gshell-wrap):not(#gshell-wrap *)::before,*:not(#gshell-wrap):not(#gshell-wrap *)::after{animation:none!important;transition:none!important;background-image:none!important;box-shadow:none!important;}';" +
            "var animCss='#gshell-dock,#gshell-handle,#gshell-panel,.gs-btn{-webkit-tap-highlight-color:transparent!important;outline:none!important;user-select:none!important;}#gshell-dock{transition:transform 0.24s cubic-bezier(0.2,0.8,0.2,1);}.gs-btn{transition:transform 0.12s ease!important;}.gs-btn:active{transform:scale(0.88)!important;}@keyframes gsSpin{0%{transform:rotate(0deg)}100%{transform:rotate(360deg)}}@keyframes gsBlink{0%,100%{opacity:1;transform:scale(1)}50%{opacity:0.12;transform:scale(0.65)}}@keyframes gsFlip{0%{transform:translate(0,0) rotate(0deg);opacity:1}45%{transform:translate(7px,-7px) rotate(14deg);opacity:0}55%{transform:translate(-5px,5px) rotate(-6deg);opacity:0}100%{transform:translate(0,0) rotate(0deg);opacity:1}}.gs-anim-spin svg{animation:gsSpin 0.42s cubic-bezier(0.3,0.9,0.3,1)!important;}.gs-anim-stars .st1{animation:gsBlink 0.22s ease 0s!important;}.gs-anim-stars .st2{animation:gsBlink 0.22s ease 0.13s!important;}.gs-anim-stars .st3{animation:gsBlink 0.22s ease 0.26s!important;}.gs-anim-flip .pg-top{transform-origin:center;animation:gsFlip 0.44s ease!important;}';" +
            "st.innerHTML=':root{color-scheme:dark!important;--gm3-sys-color-surface:'+pBg+'!important;--gm3-sys-color-surface-container:'+pBg+'!important;--gm3-sys-color-surface-container-low:'+pBg+'!important;--gm3-sys-color-surface-container-high:'+bBg+'!important;--gm3-sys-color-surface-container-highest:'+bBg+'!important;}'+hideTop+bgCss+inputClean+msgClean+noAnim+animCss;" +
            "var hd=document.getElementById('gshell-handle'),pn=document.getElementById('gshell-panel');if(hd){hd.style.background=pBg;hd.style.borderColor=pBr;}if(pn){pn.style.background=pBg;pn.style.borderColor=pBr;}document.querySelectorAll('.gs-btn').forEach(function(b){b.style.background=bBg;b.style.borderColor=bBr;});document.querySelectorAll('#gshell-panel svg').forEach(function(s){s.setAttribute('stroke',icCol);});}" +
            "if(!document.body)return;" +
            "if(document.getElementById('gshell-wrap'))return;" +
            "var wrap=document.createElement('div');wrap.id='gshell-wrap';" +
            "var dock=document.createElement('div');dock.id='gshell-dock';dock.style.cssText='position:fixed;top:50%;right:0;transform:translate(calc(100% - 22px),-50%);z-index:2147483647;display:flex;flex-direction:row;align-items:center;touch-action:none;';" +
            "var hdl=document.createElement('div');hdl.id='gshell-handle';hdl.style.cssText='width:22px;height:60px;border-radius:10px 0 0 10px;background:'+pBg+';border:1px solid '+pBr+';border-right:none;box-shadow:-3px 0 12px rgba(0,0,0,0.9);display:flex;align-items:center;justify-content:center;gap:3px;cursor:pointer;flex-shrink:0;';" +
            "hdl.innerHTML='<span style=\"width:2px;height:24px;background:#71717A;border-radius:2px;\"></span><span style=\"width:2px;height:24px;background:#71717A;border-radius:2px;\"></span>';" +
            "var p=document.createElement('div');p.id='gshell-panel';p.style.cssText='display:flex;flex-direction:column;gap:8px;background:'+pBg+';padding:8px;border-radius:16px 0 0 16px;border:1px solid '+pBr+';border-right:none;box-shadow:-6px 4px 22px rgba(0,0,0,0.95);';" +
            "var isOpen=false,sx=0,startShift=0,dragging=false;" +
            "function panelW(){return p.offsetWidth||66;}" +
            "function setShift(px){dock.style.transform='translate('+px+'px,-50%)';}" +
            "function openP(){isOpen=true;dock.style.transition='transform 0.24s cubic-bezier(0.2,0.8,0.2,1)';setShift(0);}" +
            "function closeP(){isOpen=false;dock.style.transition='transform 0.24s cubic-bezier(0.2,0.8,0.2,1)';setShift(panelW());}" +
            "hdl.addEventListener('touchstart',function(e){e.stopPropagation();sx=e.touches[0].clientX;startShift=isOpen?0:panelW();dragging=true;dock.style.transition='none';},{passive:true});" +
            "hdl.addEventListener('touchmove',function(e){if(!dragging)return;var dx=e.touches[0].clientX-sx;var cur=Math.max(0,Math.min(panelW(),startShift+dx));setShift(cur);},{passive:true});" +
            "hdl.addEventListener('touchend',function(e){if(!dragging)return;dragging=false;var ex=e.changedTouches[0]?e.changedTouches[0].clientX:sx;var dx=ex-sx;if(Math.abs(dx)<6){if(isOpen)closeP();else openP();}else if(dx<-16){openP();}else if(dx>16){closeP();}else{if(isOpen)openP();else closeP();}});" +
            "hdl.onclick=function(e){e.stopPropagation();if(isOpen)closeP();else openP();};" +
            "document.addEventListener('touchstart',function(e){if(isOpen&&!dock.contains(e.target))closeP();},{passive:true});" +
            "document.addEventListener('click',function(e){if(isOpen&&!dock.contains(e.target))closeP();});" +
            "function svgIcon(paths){return '<svg xmlns=\"" + svgNs + "\" width=\"34\" height=\"34\" viewBox=\"0 0 24 24\" fill=\"none\" stroke=\"'+icCol+'\" stroke-width=\"1.8\" stroke-linecap=\"round\" stroke-linejoin=\"round\" style=\"display:block;\">'+paths+'</svg>';}" +
            "var icSet=svgIcon('<path d=\"M10.325 4.317c.426 -1.756 2.924 -1.756 3.35 0a1.724 1.724 0 0 0 2.573 1.066c1.543 -.94 3.31 .826 2.37 2.37a1.724 1.724 0 0 0 1.065 2.572c1.756 .426 1.756 2.924 0 3.35a1.724 1.724 0 0 0 -1.066 2.573c.94 1.543 -.826 3.31 -2.37 2.37a1.724 1.724 0 0 0 -2.572 1.065c-.426 1.756 -2.924 1.756 -3.35 0a1.724 1.724 0 0 0 -2.573 -1.066c-1.543 .94 -3.31 -.826 -2.37 -2.37a1.724 1.724 0 0 0 -1.065 -2.572c-1.756 -.426 -1.756 -2.924 0 -3.35a1.724 1.724 0 0 0 1.066 -2.573c-.94 -1.543 .826 -3.31 2.37 -2.37c1 .608 2.296 .07 2.572 -1.065z\"/><path d=\"M9 12a3 3 0 1 0 6 0a3 3 0 0 0 -6 0\"/>');" +
            "var icPts=svgIcon('<path class=\"st1\" d=\"M16 18a2 2 0 0 1 2 2a2 2 0 0 1 2 -2a2 2 0 0 1 -2 -2a2 2 0 0 1 -2 2z\"/><path class=\"st2\" d=\"M16 6a2 2 0 0 1 2 2a2 2 0 0 1 2 -2a2 2 0 0 1 -2 -2a2 2 0 0 1 -2 2z\"/><path class=\"st3\" d=\"M9 18a6 6 0 0 1 6 -6a6 6 0 0 1 -6 -6a6 6 0 0 1 -6 6a6 6 0 0 1 6 6z\"/>');" +
            "var icClip=svgIcon('<path d=\"M9 5h-2a2 2 0 0 0 -2 2v12a2 2 0 0 0 2 2h10a2 2 0 0 0 2 -2v-12a2 2 0 0 0 -2 -2h-2\"/><rect x=\"9\" y=\"3\" width=\"6\" height=\"4\" rx=\"2\"/><g class=\"pg-top\"><path d=\"M9 12h6\"/><path d=\"M9 16h4\"/></g>');" +
            "var icPlus=svgIcon('<path d=\"M12 5l0 14\"/><path d=\"M5 12l14 0\"/>');" +
            "var icClose=svgIcon('<path d=\"M18 6l-12 12\"/><path d=\"M6 6l12 12\"/>');" +
            "function btn(svg,animCls,fn){var b=document.createElement('button');b.type='button';b.className='gs-btn';b.innerHTML=svg;b.style.cssText='background:'+bBg+';border:1px solid '+bBr+';border-radius:12px;width:48px;height:48px;padding:0;margin:0;display:flex;align-items:center;justify-content:center;box-shadow:0 3px 10px rgba(0,0,0,0.8);cursor:pointer;';b.onclick=function(e){e.preventDefault();e.stopPropagation();b.classList.remove(animCls);void b.offsetWidth;b.classList.add(animCls);setTimeout(function(){closeP();fn();},340);};return b;}" +
            "p.appendChild(btn(icSet,'gs-anim-spin',function(){AndroidBridge.openSettings(window.location.href);}));" +
            "p.appendChild(btn(icPts,'gs-anim-stars',function(){AndroidBridge.openParticlesSettings();}));" +
            "p.appendChild(btn(icClip,'gs-anim-flip',function(){AndroidBridge.openTransferDialog();}));" +
            "p.appendChild(btn(icPlus,'gs-anim-spin',function(){AndroidBridge.newTab();}));" +
            "p.appendChild(btn(icClose,'gs-anim-spin',function(){AndroidBridge.closeTab();}));" +
            "dock.appendChild(hdl);dock.appendChild(p);wrap.appendChild(dock);document.body.appendChild(wrap);setTimeout(closeP,10);}" +
            "apply();" +
            "if(!window.gshellTimer){window.gshellTimer=setInterval(function(){apply();try{" +
            "document.querySelectorAll('[data-container-id=\"main-col\"]').forEach(function(mc){var root=mc.parentElement||mc;root.querySelectorAll('button,[role=\"button\"]').forEach(function(b){var lb=((b.getAttribute('aria-label')||'')+' '+(b.innerText||'')).toLowerCase();if(lb.indexOf('копир')===-1&&lb.indexOf('copy')===-1&&lb.indexOf('источ')===-1&&lb.indexOf('source')===-1){b.style.setProperty('display','none','important');}});});document.querySelectorAll('span,div,p').forEach(function(el){if(el.children.length===0){var t=(el.innerText||'').trim();if(t.indexOf('ИИ может ошибаться')!==-1||t.indexOf('Проверяйте его ответы')!==-1||t.indexOf('AI can make mistakes')!==-1)el.style.setProperty('display','none','important');}});var turns=document.querySelectorAll('[jsname=\"y5v2y\"],[data-container-id=\"main-col\"]');" +
            "if(turns.length>10){for(var k=0;k<turns.length-10;k++){var blk=turns[k];while(blk&&blk.parentElement&&blk.parentElement!==document.body&&blk.parentElement.id!=='gshell-wrap'&&!blk.parentElement.contains(document.querySelector('textarea'))&&blk.parentElement.querySelectorAll('[jsname=\"y5v2y\"],[data-container-id=\"main-col\"]').length===1){blk=blk.parentElement;}if(blk&&blk.id!=='gshell-wrap'&&!blk.contains(document.querySelector('textarea'))){blk.innerHTML='';blk.style.display='none';blk.remove();}}}" +
            "}catch(e){}},3500);}})();";
        targetWv.evaluateJavascript(js, null);
    }

    private void insertTextToWeb(final String text) {
        final WebView wv = getActiveWebView();
        if (wv == null) return;
        final String cleanText = text == null ? "" : text.replaceAll("[\\u200B-\\u200D\\uFEFF\\r]", "").replace('\u00A0', ' ');
        ClipboardManager cb = (ClipboardManager) getSystemService(Context.CLIPBOARD_SERVICE);
        cb.setPrimaryClip(ClipData.newPlainText("Prompt", cleanText));
        final String quoted = org.json.JSONObject.quote(cleanText);
        wv.requestFocus();
        wv.postDelayed(new Runnable() {
            @Override
            public void run() {
                String js = "(function(){var txt=" + quoted + ";var list=document.querySelectorAll('textarea,[contenteditable=\"true\"],input[type=\"text\"]');var target=null;for(var i=list.length-1;i>=0;i--){var el=list.item(i);var r=el.getBoundingClientRect();if(r.width>40&&r.height>15){target=el;break;}}if(!target)return;target.click();target.focus();if(target.tagName==='TEXTAREA'||target.tagName==='INPUT'){var proto=target.tagName==='TEXTAREA'?window.HTMLTextAreaElement.prototype:window.HTMLInputElement.prototype;var desc=Object.getOwnPropertyDescriptor(proto,'value');if(desc&&desc.set){desc.set.call(target,txt);}else{target.value=txt;}target.dispatchEvent(new Event('input',{bubbles:true}));target.dispatchEvent(new Event('change',{bubbles:true}));}else{try{document.execCommand('selectAll',false,null);document.execCommand('insertText',false,txt);}catch(e){target.innerText=txt;}target.dispatchEvent(new Event('input',{bubbles:true}));}})();";
                wv.evaluateJavascript(js, null);
            }
        }, 260);
        Toast.makeText(this, "Текст вставлен и скопирован!", Toast.LENGTH_SHORT).show();
    }

        private String[] getThemeColors() {
        int t = prefs.getInt("ui_theme", 0);
        if (t == 1) return new String[]{"#050A18", "#1E40AF", "#0A132C", "#2563EB", "#DBEAFE"};
        if (t == 2) return new String[]{"#120508", "#991B1B", "#1D080D", "#DC2626", "#FEE2E2"};
        if (t == 3) return new String[]{"#040A04", "#22C55E", "#091409", "#EAB308", "#4ADE80"};
        return new String[]{"#0A0A0E", "#2A2A35", "#111116", "#2A2A35", "#E2E8F0"};
    }

    private GradientDrawable makeCardBg(String fillHex, String strokeHex, int radiusPx) {
        GradientDrawable gd = new GradientDrawable();
        gd.setColor(Color.parseColor(fillHex));
        gd.setCornerRadius(radiusPx);
        gd.setStroke(2, Color.parseColor(strokeHex));
        return gd;
    }

    private void styleDialogWindow(AlertDialog dlg) {
        if (dlg.getWindow() != null) {
            GradientDrawable bg = new GradientDrawable();
            bg.setColor(Color.parseColor("#0A0A0E"));
            bg.setCornerRadius(5f);
            bg.setStroke(2, Color.parseColor("#2E2E3A"));
            dlg.getWindow().setBackgroundDrawable(bg);
        }
    }

    public class WebAppInterface {
        Context mContext;
        TabItem ownerTab;
        WebAppInterface(Context c, TabItem t) { mContext = c; ownerTab = t; }
        private void showToast(final String msg) { runOnUiThread(new Runnable() { @Override public void run() { Toast.makeText(mContext, msg, Toast.LENGTH_SHORT).show(); } }); }

        @JavascriptInterface
        public void openSettings(final String currentUrl) {
            runOnUiThread(new Runnable() {
                @Override
                public void run() {
                    ScrollView sv = new ScrollView(MainActivity.this);
                    LinearLayout box = new LinearLayout(MainActivity.this);
                    box.setOrientation(LinearLayout.VERTICAL); box.setPadding(24, 18, 24, 22); sv.addView(box);
                    TextView lblUrl = new TextView(MainActivity.this);
                    lblUrl.setText("Стартовая ссылка чата:"); lblUrl.setTextColor(Color.parseColor("#94A3B8")); lblUrl.setTextSize(12); box.addView(lblUrl);
                    final EditText editUrl = new EditText(MainActivity.this);
                    editUrl.setText(prefs.getString("start_url", DEFAULT_URL)); editUrl.setTextColor(Color.WHITE);
                    editUrl.setBackground(makeCardBg(getThemeColors()[2], getThemeColors()[3], 5)); editUrl.setPadding(16, 12, 16, 12); editUrl.setTextSize(12); editUrl.setSingleLine(true); box.addView(editUrl);
                    Button btnUseCurrent = new Button(MainActivity.this);
                    btnUseCurrent.setText("Подставить текущую открытую ссылку"); btnUseCurrent.setTextColor(Color.WHITE);
                    btnUseCurrent.setBackground(makeCardBg(getThemeColors()[2], getThemeColors()[3], 5)); btnUseCurrent.setTextSize(11);
                    LinearLayout.LayoutParams uLp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
                    uLp.setMargins(0, 8, 0, 14); btnUseCurrent.setLayoutParams(uLp);
                    btnUseCurrent.setOnClickListener(new View.OnClickListener() { @Override public void onClick(View v) { editUrl.setText(currentUrl); } }); box.addView(btnUseCurrent);
                    TextView lblTh = new TextView(MainActivity.this);
                    lblTh.setText("Цветовая схема интерфейса:"); lblTh.setTextColor(Color.parseColor("#94A3B8")); lblTh.setTextSize(12); box.addView(lblTh);
                    LinearLayout thRow = new LinearLayout(MainActivity.this);
                    thRow.setOrientation(LinearLayout.HORIZONTAL); thRow.setPadding(0, 6, 0, 14);
                    final String[] thNames = new String[]{"Строгая", "Вечерняя", "Дракула", "Терминал"};
                    final String[][] thPal = new String[][]{{"#111116","#2A2A35"},{"#0A132C","#2563EB"},{"#1D080D","#DC2626"},{"#091409","#22C55E"}};
                    for (int ti = 0; ti < 4; ti++) {
                        final int idx = ti;
                        Button tb = new Button(MainActivity.this);
                        tb.setText(thNames[ti]); tb.setTextColor(Color.WHITE); tb.setTextSize(10);
                        tb.setPadding(8, 4, 8, 4); tb.setMinHeight(0); tb.setMinimumHeight(0);
                        tb.setBackground(makeCardBg(thPal[ti][0], thPal[ti][1], 5));
                        LinearLayout.LayoutParams tlp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
                        tlp.setMargins(ti == 0 ? 0 : 6, 0, 0, 0); tb.setLayoutParams(tlp);
                        tb.setOnClickListener(new View.OnClickListener() {
                            @Override public void onClick(View v) {
                                prefs.edit().putInt("ui_theme", idx).apply();
                                for (int k = 0; k < tabs.size(); k++) injectPanel(tabs.get(k).webView);
                                showToast("Тема: " + thNames[idx]);
                            }
                        });
                        thRow.addView(tb);
                    }
                    box.addView(thRow);
                    TextView lblPr = new TextView(MainActivity.this);
                    lblPr.setText("Мои правила и промпт:"); lblPr.setTextColor(Color.parseColor("#94A3B8")); lblPr.setTextSize(12); box.addView(lblPr);
                    final EditText edit = new EditText(MainActivity.this);
                    edit.setText(prefs.getString("custom_prompt", DEFAULT_PROMPT)); edit.setHint("Пусто"); edit.setHintTextColor(Color.parseColor("#64748B")); edit.setTextColor(Color.WHITE);
                    edit.setBackground(makeCardBg(getThemeColors()[2], getThemeColors()[3], 5)); edit.setPadding(16, 12, 16, 12); edit.setTextSize(12);
                    edit.setMinLines(5); edit.setMaxLines(8); edit.setGravity(Gravity.TOP | Gravity.START); box.addView(edit);
                    LinearLayout btnRow = new LinearLayout(MainActivity.this);
                    btnRow.setOrientation(LinearLayout.HORIZONTAL); btnRow.setGravity(Gravity.END); btnRow.setPadding(0, 18, 0, 0);
                    Button btnSave = new Button(MainActivity.this);
                    btnSave.setText("Сохранить"); btnSave.setTextColor(Color.WHITE); btnSave.setBackground(makeCardBg(getThemeColors()[2], getThemeColors()[3], 5));
                    LinearLayout.LayoutParams bLp1 = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
                    bLp1.setMargins(0, 0, 12, 0); btnSave.setLayoutParams(bLp1);
                    Button btnInsert = new Button(MainActivity.this);
                    btnInsert.setText("Вставить промпт"); btnInsert.setTextColor(Color.WHITE); btnInsert.setBackground(makeCardBg(getThemeColors()[2], getThemeColors()[3], 5));
                    btnRow.addView(btnSave); btnRow.addView(btnInsert); box.addView(btnRow);
                    final AlertDialog dlg = new AlertDialog.Builder(MainActivity.this, android.R.style.Theme_DeviceDefault_Dialog_Alert).setTitle("Настройки и Промпт").setView(sv).create();
                    btnSave.setOnClickListener(new View.OnClickListener() { @Override public void onClick(View v) { prefs.edit().putString("custom_prompt", edit.getText().toString()).putString("start_url", editUrl.getText().toString().trim()).apply(); dlg.dismiss(); showToast("Настройки сохранены!"); } });
                    btnInsert.setOnClickListener(new View.OnClickListener() { @Override public void onClick(View v) { String val = edit.getText().toString(); prefs.edit().putString("custom_prompt", val).putString("start_url", editUrl.getText().toString().trim()).apply(); dlg.dismiss(); insertTextToWeb(val); } });
                    dlg.show(); styleDialogWindow(dlg);
                }
            });
        }

        @JavascriptInterface
        public void openParticlesSettings() {
            runOnUiThread(new Runnable() {
                @Override
                public void run() {
                    ScrollView sv = new ScrollView(MainActivity.this);
                    LinearLayout box = new LinearLayout(MainActivity.this);
                    box.setOrientation(LinearLayout.VERTICAL); box.setPadding(24, 18, 24, 22); sv.addView(box);
                    final boolean[] isOn = new boolean[]{prefs.getBoolean("particles_on", true)};
                    final int[] cnt = new int[]{prefs.getInt("pt_count", 26)};
                    final int[] spd = new int[]{prefs.getInt("pt_speed", 10)};
                    final int[] lnk = new int[]{prefs.getInt("pt_link", 65)};
                    final int[] sz = new int[]{prefs.getInt("pt_size", 32)};
                    final int[] col = new int[]{prefs.getInt("pt_color", Color.parseColor("#6366F1"))};
                    final Button btnToggle = new Button(MainActivity.this);
                    btnToggle.setText(isOn[0] ? "Выкл частицы (сейчас АКТИВНЫ)" : "Вкл частицы (сейчас ВЫКЛЮЧЕНЫ)");
                    btnToggle.setTextColor(Color.WHITE); btnToggle.setBackground(makeCardBg(getThemeColors()[2], getThemeColors()[3], 5));
                    box.addView(btnToggle);
                    final Runnable liveUpdate = new Runnable() {
                        @Override
                        public void run() {
                            prefs.edit().putBoolean("particles_on", isOn[0]).putInt("pt_count", cnt[0]).putInt("pt_speed", spd[0]).putInt("pt_link", lnk[0]).putInt("pt_size", sz[0]).putInt("pt_color", col[0]).apply();
                            particlesView.applyConfig(isOn[0], cnt[0], spd[0], lnk[0], sz[0], col[0]);
                            for (int i = 0; i < tabs.size(); i++) applyWebBg(tabs.get(i).webView);
                        }
                    };
                    btnToggle.setOnClickListener(new View.OnClickListener() {
                        @Override
                        public void onClick(View v) {
                            isOn[0] = !isOn[0];
                            btnToggle.setText(isOn[0] ? "Выкл частицы (сейчас АКТИВНЫ)" : "Вкл частицы (сейчас ВЫКЛЮЧЕНЫ)");
                            liveUpdate.run(); injectPanel(getActiveWebView());
                        }
                    });
                    addSlider(box, "Количество точек", cnt[0], 5, 80, new ValueCallback<Integer>() { @Override public void onReceiveValue(Integer v) { cnt[0] = v; liveUpdate.run(); } });
                    addSlider(box, "Скорость движения", spd[0], 1, 35, new ValueCallback<Integer>() { @Override public void onReceiveValue(Integer v) { spd[0] = v; liveUpdate.run(); } });
                    addSlider(box, "Связь между точками (дистанция)", lnk[0], 0, 160, new ValueCallback<Integer>() { @Override public void onReceiveValue(Integer v) { lnk[0] = v; liveUpdate.run(); } });
                    addSlider(box, "Размер точек", sz[0], 10, 80, new ValueCallback<Integer>() { @Override public void onReceiveValue(Integer v) { sz[0] = v; liveUpdate.run(); } });
                    TextView lblCol = new TextView(MainActivity.this);
                    lblCol.setText("\nЦвет частиц и связей:"); lblCol.setTextColor(Color.parseColor("#94A3B8")); lblCol.setTextSize(12); box.addView(lblCol);
                    LinearLayout colorRow = new LinearLayout(MainActivity.this);
                    colorRow.setOrientation(LinearLayout.HORIZONTAL); colorRow.setGravity(Gravity.CENTER); colorRow.setPadding(0, 12, 0, 4);
                    String[] palette = new String[]{"#6366F1", "#10B981", "#06B6D4", "#F59E0B", "#EC4899", "#71717A", "#E2E8F0"};
                    for (int i = 0; i < palette.length; i++) {
                        final int cVal = Color.parseColor(palette[i]);
                        View swatch = new View(MainActivity.this);
                        LinearLayout.LayoutParams slp = new LinearLayout.LayoutParams(dp(34), dp(34));
                        slp.setMargins(dp(5), 0, dp(5), 0); swatch.setLayoutParams(slp);
                        GradientDrawable sgd = new GradientDrawable(); sgd.setShape(GradientDrawable.OVAL); sgd.setColor(cVal); sgd.setStroke(dp(2), Color.parseColor("#3F3F50"));
                        swatch.setBackground(sgd);
                        swatch.setOnClickListener(new View.OnClickListener() { @Override public void onClick(View v) { col[0] = cVal; liveUpdate.run(); } });
                        colorRow.addView(swatch);
                    }
                    box.addView(colorRow);
                    AlertDialog dlg = new AlertDialog.Builder(MainActivity.this, android.R.style.Theme_DeviceDefault_Dialog_Alert).setTitle("Настройки частиц (Particles)").setView(sv).create();
                    dlg.show(); styleDialogWindow(dlg);
                }
            });
        }

        private void addSlider(LinearLayout parent, final String title, int current, final int min, int max, final ValueCallback<Integer> onChange) {
            final TextView tv = new TextView(MainActivity.this);
            tv.setText("\n" + title + ": " + current); tv.setTextColor(Color.parseColor("#CBD5E1")); tv.setTextSize(12); parent.addView(tv);
            SeekBar sb = new SeekBar(MainActivity.this);
            sb.setMax(max - min); sb.setProgress(Math.max(0, current - min));
            sb.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
                @Override public void onProgressChanged(SeekBar seekBar, int progress, boolean fromUser) { int val = min + progress; tv.setText("\n" + title + ": " + val); if (fromUser) onChange.onReceiveValue(val); }
                @Override public void onStartTrackingTouch(SeekBar seekBar) {}
                @Override public void onStopTrackingTouch(SeekBar seekBar) {}
            });
            parent.addView(sb);
        }

        @JavascriptInterface public void copyDebug(final String txt){runOnUiThread(new Runnable(){@Override public void run(){ClipboardManager cb=(ClipboardManager)getSystemService(Context.CLIPBOARD_SERVICE);cb.setPrimaryClip(ClipData.newPlainText("DOM",txt));try{java.io.FileOutputStream fos=new java.io.FileOutputStream("/sdcard/Download/dom_dump.txt");fos.write(txt.getBytes("UTF-8"));fos.close();}catch(Exception ignored){}Toast.makeText(MainActivity.this,"DOM в буфере и Download/dom_dump.txt!",Toast.LENGTH_SHORT).show();}});}
        @JavascriptInterface public void newTab() { runOnUiThread(new Runnable() { @Override public void run() { addNewTab(String.valueOf(System.currentTimeMillis()), getStartUrl(), true); } }); }
        @JavascriptInterface public void closeTab() { runOnUiThread(new Runnable() { @Override public void run() { closeCurrentTab(); } }); }

        @JavascriptInterface
        public void openTransferDialog() {
            runOnUiThread(new Runnable() {
                @Override
                public void run() {
                    ScrollView sv = new ScrollView(MainActivity.this);
                    LinearLayout box = new LinearLayout(MainActivity.this);
                    box.setOrientation(LinearLayout.VERTICAL); box.setPadding(24, 18, 24, 22); sv.addView(box);
                    TextView lblTr = new TextView(MainActivity.this);
                    lblTr.setText("Текст запроса для переноса контекста в новый чат:"); lblTr.setTextColor(Color.parseColor("#94A3B8")); lblTr.setTextSize(12); box.addView(lblTr);
                    final EditText editTr = new EditText(MainActivity.this);
                    editTr.setText(prefs.getString("transfer_prompt", DEFAULT_TRANSFER)); editTr.setHint("Пусто"); editTr.setHintTextColor(Color.parseColor("#64748B")); editTr.setTextColor(Color.WHITE);
                    editTr.setBackground(makeCardBg(getThemeColors()[2], getThemeColors()[3], 5)); editTr.setPadding(16, 12, 16, 12); editTr.setTextSize(12);
                    editTr.setMinLines(6); editTr.setMaxLines(10); editTr.setGravity(Gravity.TOP | Gravity.START); box.addView(editTr);
                    LinearLayout btnRow = new LinearLayout(MainActivity.this);
                    btnRow.setOrientation(LinearLayout.HORIZONTAL); btnRow.setGravity(Gravity.END); btnRow.setPadding(0, 18, 0, 0);
                    Button btnSave = new Button(MainActivity.this);
                    btnSave.setText("Сохранить"); btnSave.setTextColor(Color.WHITE); btnSave.setBackground(makeCardBg(getThemeColors()[2], getThemeColors()[3], 5));
                    LinearLayout.LayoutParams bLp1 = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
                    bLp1.setMargins(0, 0, 12, 0); btnSave.setLayoutParams(bLp1);
                    Button btnInsert = new Button(MainActivity.this);
                    btnInsert.setText("Вставить промпт"); btnInsert.setTextColor(Color.WHITE); btnInsert.setBackground(makeCardBg(getThemeColors()[2], getThemeColors()[3], 5));
                    btnRow.addView(btnSave); btnRow.addView(btnInsert); box.addView(btnRow);
                    final AlertDialog dlg = new AlertDialog.Builder(MainActivity.this, android.R.style.Theme_DeviceDefault_Dialog_Alert).setTitle("Перенос чата (Сжатие)").setView(sv).create();
                    btnSave.setOnClickListener(new View.OnClickListener() { @Override public void onClick(View v) { prefs.edit().putString("transfer_prompt", editTr.getText().toString()).apply(); dlg.dismiss(); showToast("Текст переноса сохранен!"); } });
                    btnInsert.setOnClickListener(new View.OnClickListener() { @Override public void onClick(View v) { String val = editTr.getText().toString(); prefs.edit().putString("transfer_prompt", val).apply(); dlg.dismiss(); insertTextToWeb(val); } });
                    dlg.show(); styleDialogWindow(dlg);
                }
            });
        }
    }

    @Override
    public void onBackPressed() {
        WebView wv = getActiveWebView();
        if (wv != null && wv.canGoBack()) wv.goBack();
        else super.onBackPressed();
    }
}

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
private ChatHistoryManager historyMgr;
private final List<TabItem> tabs = new ArrayList<TabItem>();
private int activeTabIndex = 0;
private ValueCallback<Uri[]> filePathCallback;
private Uri cameraPhotoUri;
private float touchStartX = 0f, touchStartY = 0f;
private boolean isSwipingTab = false;
private static final int FILE_CHOOSER_REQ = 202;
private static final String DEFAULT_URL = getDefaultUrl();
private static final String DEFAULT_PROMPT = "ПРАВИЛА ОТВЕТА И СБОРКИ:\n1. Пиши весь код максимально компактно (минифицированно, без лишних отступов, пробелов и пустых строк).\n2. Сборка APK идет в Termux на Android 9 (Java 21) без Gradle:\n- Ресурсы aapt2 компилируются с -I /system/framework/framework-res.apk (сначала aapt2 compile --dir res -o build/res.zip)\n- Классы javac компилируются с -classpath android.jar (урезанный 3.14 МБ)\n- В Java запрещены лямбда-выражения (() ->), используй только анонимные классы (new Runnable()), т.к. в android.jar нет MethodHandles.\n- API 26+ методы (NotificationChannel, startForegroundService) вызывать через Reflection.\n- Длинные URL в bash склеивай по частям.";
private static final String DEFAULT_TRANSFER = "Бро, этот чат уже сильно тормозит, поэтому мы переезжаем в новый чистый чат. Сформируй, пожалуйста, одним компактным bash-блоком для Termux файл AI_CONTEXT.md в корне нашего текущего проекта и сразу запушь его в мой репозиторий на GitHub (аккаунт b0HDJ0PH0). Внутри подробно распиши: 1) Цель, архитектуру, все файлы и текущий этап. 2) Мою среду (Android 9, Root, Termux, сборка без Gradle с урезанным android.jar и системным framework-res.apk, Java 21 без лямбд, API 26+ через Reflection, компактный код без лишних отступов). 3) Все решенные баги. 4) Пуш на GitHub через gh или токен. Выдай только один готовый bash-блок без лишнего текста!";

private static String getDefaultUrl() {
return "https://" + "www.google" + ".com/search?udm=50&cs=1";
}

private static class TabItem {
String sessionId;
String url;
WebView webView;
TabItem(String id, String u, WebView wv) { sessionId = id; url = u; webView = wv; }
}

private static class ParticlesView extends View {
private static final int MAX_PTS = 80;
private final Paint dotPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
private final Paint linePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
private final float[] px = new float[MAX_PTS];
private final float[] py = new float[MAX_PTS];
private final float[] vx = new float[MAX_PTS];
private final float[] vy = new float[MAX_PTS];
private boolean inited = false;
private boolean active = true;
private int count = 26;
private float speedMult = 1.0f;
private float linkDistSq = 32000f;
private float dotRadius = 3.2f;
private int baseColor = Color.parseColor("#6366F1");

public ParticlesView(Context c) {
super(c);
linePaint.setStrokeWidth(1.5f);
updatePaints();
}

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
px[i] = r.nextFloat() * w;
py[i] = r.nextFloat() * h;
vx[i] = (r.nextFloat() - 0.5f) * 1.2f;
vy[i] = (r.nextFloat() - 0.5f) * 1.2f;
}
inited = true;
}

@Override
protected void onDraw(Canvas canvas) {
if (!active) return;
int w = getWidth(), h = getHeight();
if (w <= 0 || h <= 0) return;
if (!inited) initPts(w, h);
int cr = Color.red(baseColor), cg = Color.green(baseColor), cb = Color.blue(baseColor);
for (int i = 0; i < count; i++) {
px[i] += vx[i] * speedMult;
py[i] += vy[i] * speedMult;
if (px[i] < 0) { px[i] = 0; vx[i] *= -1; }
else if (px[i] > w) { px[i] = w; vx[i] *= -1; }
if (py[i] < 0) { py[i] = 0; vy[i] *= -1; }
else if (py[i] > h) { py[i] = h; vy[i] *= -1; }
canvas.drawCircle(px[i], py[i], dotRadius, dotPaint);
if (linkDistSq > 100f) {
for (int j = i + 1; j < count; j++) {
float dx = px[i] - px[j], dy = py[i] - py[j];
float d2 = dx * dx + dy * dy;
if (d2 < linkDistSq) {
int alpha = (int) (80 * (1f - d2 / linkDistSq));
linePaint.setColor(Color.argb(alpha, cr, cg, cb));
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
historyMgr = new ChatHistoryManager(this);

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
int padH = dp(10), padV = dp(5);
dotsBar.setPadding(padH, padV, padH, padV);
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

private int dp(int v) {
return Math.round(v * getResources().getDisplayMetrics().density);
}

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
String id = o.optString("id", String.valueOf(System.currentTimeMillis() + i));
String u = o.optString("url", getStartUrl());
addNewTab(id, u, false);
}
loaded = !tabs.isEmpty();
} catch (Exception ignored) {}
}
if (!loaded) {
addNewTab(String.valueOf(System.currentTimeMillis()), getStartUrl(), false);
savedIdx = 0;
}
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
o.put("id", t.sessionId);
o.put("url", t.url);
arr.put(o);
}
prefs.edit().putString("saved_tabs_json", arr.toString()).putInt("active_tab_index", activeTabIndex).apply();
} catch (Exception ignored) {}
}

private void applyWebBg(WebView wv) {
if (wv == null) return;
boolean pOn = prefs.getBoolean("particles_on", true);
wv.setBackgroundColor(pOn ? Color.TRANSPARENT : Color.BLACK);
}

private void addNewTab(String sessionId, String url, boolean switchToIt) {
final WebView wv = new WebView(this);
applyWebBg(wv);
wv.setVisibility(View.GONE);
WebSettings s = wv.getSettings();
s.setJavaScriptEnabled(true);
s.setDomStorageEnabled(true);
s.setDatabaseEnabled(true);
s.setAllowFileAccess(true);
s.setAllowContentAccess(true);
s.setCacheMode(WebSettings.LOAD_DEFAULT);
s.setUseWideViewPort(true);
s.setLoadWithOverviewMode(true);
s.setUserAgentString("Mozilla/5.0 (Linux; Android 10; K) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/124.0.0.0 Mobile Safari/537.36");

CookieManager cm = CookieManager.getInstance();
cm.setAcceptCookie(true);
cm.setAcceptThirdPartyCookies(wv, true);
cm.setCookie("https://" + "google" + ".com", "PREF=f6=400; path=/; domain=.google.com");

wv.setLayerType(View.LAYER_TYPE_HARDWARE, null);
final TabItem tab = new TabItem(sessionId, url, wv);
wv.addJavascriptInterface(new WebAppInterface(this, tab), "AndroidBridge");

wv.setWebChromeClient(new WebChromeClient() {
@Override
public void onPermissionRequest(final PermissionRequest request) {
runOnUiThread(new Runnable() {
@Override
public void run() { try { request.grant(request.getResources()); } catch (Exception ignored) {} }
});
}
@Override
public boolean onShowFileChooser(WebView view, ValueCallback<Uri[]> callback, FileChooserParams params) {
if (filePathCallback != null) filePathCallback.onReceiveValue(null);
filePathCallback = callback;
Intent takePic = new Intent(MediaStore.ACTION_IMAGE_CAPTURE);
if (takePic.resolveActivity(getPackageManager()) != null) {
try {
File photoFile = new File(getExternalCacheDir(), "cam_" + System.currentTimeMillis() + ".jpg");
cameraPhotoUri = Uri.fromFile(photoFile);
takePic.putExtra(MediaStore.EXTRA_OUTPUT, cameraPhotoUri);
} catch (Exception e) { takePic = null; }
} else { takePic = null; }
Intent contentIntent = new Intent(Intent.ACTION_GET_CONTENT);
contentIntent.addCategory(Intent.CATEGORY_OPENABLE);
contentIntent.setType("*/*");
Intent chooser = Intent.createChooser(contentIntent, "Выберите файл или камеру");
if (takePic != null) chooser.putExtra(Intent.EXTRA_INITIAL_INTENTS, new Intent[]{takePic});
try {
startActivityForResult(chooser, FILE_CHOOSER_REQ);
} catch (Exception e) {
filePathCallback = null;
Toast.makeText(MainActivity.this, "Ошибка открытия файлов", Toast.LENGTH_SHORT).show();
return false;
}
return true;
}
});

wv.setWebViewClient(new WebViewClient() {
@Override
public void onPageStarted(WebView v, String u, Bitmap f) {
super.onPageStarted(v, u, f);
updateTabUrl(tab, u);
injectPanel(wv);
}
@Override
public void onPageFinished(WebView v, String u) {
super.onPageFinished(v, u);
updateTabUrl(tab, u);
injectPanel(wv);
if (getActiveWebView() == wv) {
if (wv.getVisibility() != View.VISIBLE) {
wv.setAlpha(0f);
wv.setVisibility(View.VISIBLE);
wv.postDelayed(new Runnable() {
@Override
public void run() {
injectPanel(wv);
wv.animate().alpha(1f).setDuration(180).start();
}
}, 200);
} else if (wv.getAlpha() < 0.95f) {
wv.animate().alpha(1f).setDuration(160).start();
}
}
}
@Override
public void doUpdateVisitedHistory(WebView v, String u, boolean r) {
super.doUpdateVisitedHistory(v, u, r);
updateTabUrl(tab, u);
injectPanel(wv);
}
});

tabs.add(tab);
tabsContainer.addView(wv, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
wv.loadUrl(url);

if (switchToIt) {
switchToTab(tabs.size() - 1, 1, true);
} else {
updateDotsIndicator(false);
}
persistTabs();
}

private void updateTabUrl(TabItem tab, String u) {
if (u != null && u.contains("google.") && (u.contains("udm=50") || u.contains("q=") || u.contains("ei="))) {
tab.url = u;
persistTabs();
}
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
WebView w = tabs.get(i).webView;
applyWebBg(w);
if (w != prevWv && w != nextWv) w.setVisibility(View.GONE);
}

int width = tabsContainer.getWidth();
if (width <= 0) width = getResources().getDisplayMetrics().widthPixels;

if (animate && prevWv != null && nextWv != null && prevWv != nextWv && dir != 0) {
nextWv.setTranslationX(dir > 0 ? width * 0.25f : -width * 0.25f);
nextWv.setAlpha(0.3f);
nextWv.setVisibility(View.VISIBLE);
nextWv.animate().translationX(0f).alpha(1f).setDuration(220).start();
prevWv.animate().translationX(dir > 0 ? -width * 0.25f : width * 0.25f).alpha(0f).setDuration(200).withEndAction(new Runnable() {
@Override
public void run() {
prevWv.setVisibility(View.GONE);
prevWv.setTranslationX(0f);
prevWv.setAlpha(1f);
}
}).start();
} else if (nextWv != null) {
if (prevWv != null && prevWv != nextWv) prevWv.setVisibility(View.GONE);
nextWv.setTranslationX(0f);
nextWv.setAlpha(1f);
nextWv.setVisibility(View.VISIBLE);
}

if (nextWv != null) {
nextWv.onResume();
nextWv.invalidate();
injectPanel(nextWv);
}
updateDotsIndicator(animate);
persistTabs();
}

private void closeCurrentTab() {
if (tabs.isEmpty()) return;
TabItem rem = tabs.remove(activeTabIndex);
if (rem != null && rem.webView != null) {
tabsContainer.removeView(rem.webView);
rem.webView.destroy();
}
if (tabs.isEmpty()) {
addNewTab(String.valueOf(System.currentTimeMillis()), getStartUrl(), false);
activeTabIndex = 0;
switchToTab(0, 0, false);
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
int count = tabs.size();
for (int i = 0; i < count; i++) {
boolean active = (i == activeTabIndex);
View dot = new View(this);
int size = active ? dp(11) : dp(8);
LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(size, size);
int m = dp(4);
lp.setMargins(m, 0, m, 0);
dot.setLayoutParams(lp);

GradientDrawable gd = new GradientDrawable();
gd.setShape(GradientDrawable.OVAL);
if (active) {
gd.setGradientType(GradientDrawable.RADIAL_GRADIENT);
gd.setGradientRadius(dp(9));
gd.setGradientCenter(0.35f, 0.30f);
gd.setColors(new int[]{Color.parseColor("#686875"), Color.parseColor("#18181F")});
gd.setStroke(dp(1), Color.parseColor("#8E8E9E"));
} else {
gd.setColor(Color.parseColor("#0A0A0D"));
gd.setStroke(dp(1), Color.parseColor("#52525E"));
}
dot.setBackground(gd);

if (active && animate) {
dot.setScaleX(0.45f);
dot.setScaleY(0.45f);
dot.setAlpha(0.4f);
dot.animate().scaleX(1f).scaleY(1f).alpha(1f).setDuration(240).start();
}
dotsBar.addView(dot);
}
}

@Override
public boolean dispatchTouchEvent(MotionEvent ev) {
int h = getResources().getDisplayMetrics().heightPixels;
float y = ev.getRawY();
float x = ev.getRawX();
boolean outsideInputBar = touchStartY < (h - dp(68));

switch (ev.getActionMasked()) {
case MotionEvent.ACTION_DOWN:
touchStartX = x;
touchStartY = y;
isSwipingTab = false;
break;
case MotionEvent.ACTION_MOVE:
if (!isSwipingTab && outsideInputBar) {
float dx = x - touchStartX;
float dy = y - touchStartY;
if (Math.abs(dx) > dp(34) && Math.abs(dx) > Math.abs(dy) * 1.8f) {
isSwipingTab = true;
}
}
break;
case MotionEvent.ACTION_UP:
if (isSwipingTab && tabs.size() > 1) {
float dx = x - touchStartX;
if (dx < -dp(40)) {
switchToTab(activeTabIndex + 1, 1, true);
isSwipingTab = false;
return true;
} else if (dx > dp(40)) {
switchToTab(activeTabIndex - 1, -1, true);
isSwipingTab = false;
return true;
}
}
isSwipingTab = false;
break;
}
return super.dispatchTouchEvent(ev);
}

@Override
protected void onResume() {
super.onResume();
syncParticlesFromPrefs();
final WebView wv = getActiveWebView();
if (wv != null) {
wv.onResume();
wv.resumeTimers();
wv.setVisibility(View.VISIBLE);
wv.invalidate();
wv.postDelayed(new Runnable() {
@Override
public void run() {
wv.scrollBy(0, 1);
wv.scrollBy(0, -1);
wv.invalidate();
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
filePathCallback = null;
cameraPhotoUri = null;
} else {
super.onActivityResult(requestCode, resultCode, data);
}
}

private void injectPanel(WebView targetWv) {
if (targetWv == null) return;
applyWebBg(targetWv);
boolean pOn = prefs.getBoolean("particles_on", true);
String svgNs = "http://www.w3" + ".org/2000/svg";
String js = "(function(){var pOn=" + pOn + ";function apply(){var h=document.head||document.documentElement;if(h){var st=document.getElementById('gshell-dark');if(!st){st=document.createElement('style');st.id='gshell-dark';h.appendChild(st);}var hideTop='header,#searchform,.sfbg,#top_nav,#hdtb,[role=\"navigation\"],[role=\"tablist\"],.zGVn2e,.gb_Jd,span.tFCbEd{display:none!important;height:0!important;overflow:hidden!important;}body{padding-top:26px!important;}';var bgCss=pOn?'html,body,main,section,article,#rcnt,#center_col,#cnt,#appbar{background:transparent!important;background-color:transparent!important;}pre,code{background:rgba(15,15,20,0.82)!important;}':'html,body{background:#000000!important;}';st.innerHTML=':root{color-scheme:dark!important;}'+hideTop+bgCss+'#gshell-dot,#gshell-panel,.gs-btn{-webkit-tap-highlight-color:transparent!important;outline:none!important;user-select:none!important;}#gshell-dot,#gshell-panel{transition:transform 0.22s cubic-bezier(0.2,0.8,0.2,1),opacity 0.2s ease!important;}.gs-btn{transition:transform 0.1s ease!important;}.gs-btn:active,#gshell-dot:active{transform:scale(0.86)!important;}';}if(!document.body)return;document.querySelectorAll('a,div,span').forEach(function(el){var tx=(el.innerText||'').trim();if(tx==='Картинки'||tx==='Видео'||tx==='Авиабилеты'||tx==='Покупки'){var r=el.getBoundingClientRect();if(r.top>=0&&r.top<150){var bar=el.closest('header,nav,.T47uwc,.crJ18e')||el.parentElement.parentElement.parentElement;if(bar&&bar.id!=='gshell-wrap')bar.style.display='none';}}});if(document.getElementById('gshell-wrap'))return;var wrap=document.createElement('div');wrap.id='gshell-wrap';var dot=document.createElement('div');dot.id='gshell-dot';dot.style.cssText='position:fixed;top:50%;right:6px;transform:translateY(-50%);z-index:2147483647;width:36px;height:36px;border-radius:50%;background:radial-gradient(circle at 35% 30%,#333338,#08080a 75%);box-shadow:0 4px 14px rgba(0,0,0,0.95),inset 0 1px 2px rgba(255,255,255,0.22);cursor:pointer;';var p=document.createElement('div');p.id='gshell-panel';p.style.cssText='position:fixed;top:50%;right:6px;transform:translate(130%,-50%);z-index:2147483647;display:flex;flex-direction:column;gap:8px;background:rgba(12,12,15,0.96);padding:8px;border-radius:20px;border:1px solid #262626;box-shadow:0 8px 24px rgba(0,0,0,0.95);opacity:0;pointer-events:none;';function openP(){p.style.transform='translate(0,-50%)';p.style.opacity='1';p.style.pointerEvents='auto';dot.style.transform='translate(150%,-50%)';dot.style.opacity='0';}function closeP(){p.style.transform='translate(130%,-50%)';p.style.opacity='0';p.style.pointerEvents='none';dot.style.transform='translate(0,-50%)';dot.style.opacity='1';}dot.onclick=function(e){e.stopPropagation();openP();};document.addEventListener('touchstart',function(e){if(!p.contains(e.target)&&e.target!==dot)closeP();},{passive:true});document.addEventListener('click',function(e){if(!p.contains(e.target)&&e.target!==dot)closeP();});function svgIcon(paths){return '<svg xmlns=\"" + svgNs + "\" width=\"38\" height=\"38\" viewBox=\"0 0 24 24\" fill=\"none\" stroke=\"#ffffff\" stroke-width=\"1.8\" stroke-linecap=\"round\" stroke-linejoin=\"round\" style=\"display:block;\">'+paths+'</svg>';}var icSet=svgIcon('<path d=\"M10.325 4.317c.426 -1.756 2.924 -1.756 3.35 0a1.724 1.724 0 0 0 2.573 1.066c1.543 -.94 3.31 .826 2.37 2.37a1.724 1.724 0 0 0 1.065 2.572c1.756 .426 1.756 2.924 0 3.35a1.724 1.724 0 0 0 -1.066 2.573c.94 1.543 -.826 3.31 -2.37 2.37a1.724 1.724 0 0 0 -2.572 1.065c-.426 1.756 -2.924 1.756 -3.35 0a1.724 1.724 0 0 0 -2.573 -1.066c-1.543 .94 -3.31 -.826 -2.37 -2.37a1.724 1.724 0 0 0 -1.065 -2.572c-1.756 -.426 -1.756 -2.924 0 -3.35a1.724 1.724 0 0 0 1.066 -2.573c-.94 -1.543 .826 -3.31 2.37 -2.37c1 .608 2.296 .07 2.572 -1.065z\"/><path d=\"M9 12a3 3 0 1 0 6 0a3 3 0 0 0 -6 0\"/>');var icPts=svgIcon('<path d=\"M16 18a2 2 0 0 1 2 2a2 2 0 0 1 2 -2a2 2 0 0 1 -2 -2a2 2 0 0 1 -2 2zm0 -12a2 2 0 0 1 2 2a2 2 0 0 1 2 -2a2 2 0 0 1 -2 -2a2 2 0 0 1 -2 2zm-7 12a6 6 0 0 1 6 -6a6 6 0 0 1 -6 -6a6 6 0 0 1 -6 6a6 6 0 0 1 6 6z\"/>');var icSave=svgIcon('<path d=\"M12 8l0 4l2 2\"/><path d=\"M3.05 11a9 9 0 1 1 .5 4m-.5 5v-5h5\"/>');var icZip=svgIcon('<path d=\"M5 9l4 0l0 -4\"/><path d=\"M3 3l6 6\"/><path d=\"M5 15l4 0l0 4\"/><path d=\"M3 21l6 -6\"/><path d=\"M19 9l-4 0l0 -4\"/><path d=\"M15 9l6 -6\"/><path d=\"M19 15l-4 0l0 4\"/><path d=\"M15 15l6 6\"/>');var icPlus=svgIcon('<path d=\"M12 5l0 14\"/><path d=\"M5 12l14 0\"/>');var icClose=svgIcon('<path d=\"M18 6l-12 12\"/><path d=\"M6 6l12 12\"/>');function btn(svg,bg,fn){var b=document.createElement('button');b.type='button';b.className='gs-btn';b.innerHTML=svg;b.style.cssText='background:'+bg+';border:none;border-radius:14px;width:52px;height:52px;padding:0;margin:0;display:flex;align-items:center;justify-content:center;box-shadow:0 3px 10px rgba(0,0,0,0.7);cursor:pointer;';b.onclick=function(e){e.preventDefault();e.stopPropagation();setTimeout(function(){closeP();fn();},110);};return b;}p.appendChild(btn(icSet,'#3b1d75',function(){AndroidBridge.openSettings(window.location.href);}));p.appendChild(btn(icPts,'#312e81',function(){AndroidBridge.openParticlesSettings();}));p.appendChild(btn(icSave,'#172554',function(){AndroidBridge.openHistory();}));p.appendChild(btn(icZip,'#064e3b',function(){AndroidBridge.openTransferDialog();}));p.appendChild(btn(icPlus,'#0f766e',function(){AndroidBridge.newTab();}));p.appendChild(btn(icClose,'#7f1d1d',function(){AndroidBridge.closeTab();}));wrap.appendChild(dot);wrap.appendChild(p);document.body.appendChild(wrap);}apply();if(!window.gshellTimer){window.gshellTimer=setInterval(function(){apply();try{var fq='';var out=new Array();var turns=new Array();document.querySelectorAll('span,div').forEach(function(el){if(el.getAttribute('jsname')==='y5v2y'){var t=el.innerText.trim();if(!fq)fq=t;out.push('🧑 ТЫ:\\n'+t);turns.push(el);}else if(el.getAttribute('data-container-id')==='main-col'){var cl=el.cloneNode(true);cl.querySelectorAll('.ZIumpf,.tHaXU,button,svg').forEach(function(x){x.remove();});out.push('🤖 GEMINI:\\n'+cl.innerText.trim());turns.push(el);}});if(out.length>0){AndroidBridge.syncHistory(fq,out.join('\\n\\n────────────────────\\n\\n'));}if(turns.length>10){for(var k=0;k<turns.length-10;k++){var blk=turns.at(k);while(blk&&blk.parentElement&&blk.parentElement!==document.body&&blk.parentElement.id!=='gshell-wrap'&&!blk.parentElement.contains(document.querySelector('textarea'))&&blk.parentElement.querySelectorAll('[jsname=\"y5v2y\"],[data-container-id=\"main-col\"]').length===1){blk=blk.parentElement;}if(blk&&blk.id!=='gshell-wrap'&&!blk.contains(document.querySelector('textarea'))){blk.innerHTML='';blk.style.display='none';blk.remove();}}}}catch(e){}},3000);}})();";
targetWv.evaluateJavascript(js, null);
}

private void insertTextToWeb(final String text) {
final WebView wv = getActiveWebView();
if (wv == null) return;
ClipboardManager cb = (ClipboardManager) getSystemService(Context.CLIPBOARD_SERVICE);
cb.setPrimaryClip(ClipData.newPlainText("Prompt", text));
final String quoted = org.json.JSONObject.quote(text);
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

private void showToast(final String msg) {
runOnUiThread(new Runnable() {
@Override
public void run() { Toast.makeText(mContext, msg, Toast.LENGTH_SHORT).show(); }
});
}

@JavascriptInterface
public void openSettings(final String currentUrl) {
runOnUiThread(new Runnable() {
@Override
public void run() {
ScrollView sv = new ScrollView(MainActivity.this);
LinearLayout box = new LinearLayout(MainActivity.this);
box.setOrientation(LinearLayout.VERTICAL);
box.setPadding(24, 18, 24, 22);
sv.addView(box);

TextView lblUrl = new TextView(MainActivity.this);
lblUrl.setText("Стартовая ссылка чата:");
lblUrl.setTextColor(Color.parseColor("#94A3B8"));
lblUrl.setTextSize(12);
box.addView(lblUrl);

final EditText editUrl = new EditText(MainActivity.this);
editUrl.setText(prefs.getString("start_url", DEFAULT_URL));
editUrl.setTextColor(Color.WHITE);
editUrl.setBackground(makeCardBg("#14141C", "#2E2E3E", 5));
editUrl.setPadding(16, 12, 16, 12);
editUrl.setTextSize(12);
editUrl.setSingleLine(true);
box.addView(editUrl);

Button btnUseCurrent = new Button(MainActivity.this);
btnUseCurrent.setText("Подставить текущую открытую ссылку");
btnUseCurrent.setTextColor(Color.WHITE);
btnUseCurrent.setBackground(makeCardBg("#1C1C26", "#38384A", 5));
btnUseCurrent.setTextSize(11);
LinearLayout.LayoutParams uLp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
uLp.setMargins(0, 8, 0, 14);
btnUseCurrent.setLayoutParams(uLp);
btnUseCurrent.setOnClickListener(new View.OnClickListener() {
@Override
public void onClick(View v) { editUrl.setText(currentUrl); }
});
box.addView(btnUseCurrent);

TextView lblPr = new TextView(MainActivity.this);
lblPr.setText("Мои правила и промпт:");
lblPr.setTextColor(Color.parseColor("#94A3B8"));
lblPr.setTextSize(12);
box.addView(lblPr);

final EditText edit = new EditText(MainActivity.this);
edit.setText(prefs.getString("custom_prompt", DEFAULT_PROMPT));
edit.setTextColor(Color.WHITE);
edit.setBackground(makeCardBg("#14141C", "#2E2E3E", 5));
edit.setPadding(16, 12, 16, 12);
edit.setTextSize(12);
edit.setMinLines(5);
edit.setMaxLines(8);
edit.setGravity(Gravity.TOP | Gravity.START);
box.addView(edit);



LinearLayout btnRow = new LinearLayout(MainActivity.this);
btnRow.setOrientation(LinearLayout.HORIZONTAL);
btnRow.setGravity(Gravity.END);
btnRow.setPadding(0, 18, 0, 0);

Button btnSave = new Button(MainActivity.this);
btnSave.setText("Сохранить");
btnSave.setTextColor(Color.WHITE);
btnSave.setBackground(makeCardBg("#1E293B", "#475569", 5));
LinearLayout.LayoutParams bLp1 = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
bLp1.setMargins(0, 0, 12, 0);
btnSave.setLayoutParams(bLp1);

Button btnInsert = new Button(MainActivity.this);
btnInsert.setText("Вставить промпт");
btnInsert.setTextColor(Color.WHITE);
btnInsert.setBackground(makeCardBg("#064E3B", "#10B981", 5));

btnRow.addView(btnSave);
btnRow.addView(btnInsert);
box.addView(btnRow);

final AlertDialog dlg = new AlertDialog.Builder(MainActivity.this, android.R.style.Theme_DeviceDefault_Dialog_Alert)
.setTitle("Настройки и Промпт")
.setView(sv)
.create();

btnSave.setOnClickListener(new View.OnClickListener() {
@Override
public void onClick(View v) {
prefs.edit()
.putString("custom_prompt", edit.getText().toString())

.putString("start_url", editUrl.getText().toString().trim())
.apply();
dlg.dismiss();
showToast("Настройки сохранены!");
}
});

btnInsert.setOnClickListener(new View.OnClickListener() {
@Override
public void onClick(View v) {
String val = edit.getText().toString();
prefs.edit()
.putString("custom_prompt", val)

.putString("start_url", editUrl.getText().toString().trim())
.apply();
dlg.dismiss();
insertTextToWeb(val);
}
});

dlg.show();
styleDialogWindow(dlg);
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
box.setOrientation(LinearLayout.VERTICAL);
box.setPadding(24, 18, 24, 22);
sv.addView(box);

final boolean[] isOn = new boolean[]{prefs.getBoolean("particles_on", true)};
final int[] cnt = new int[]{prefs.getInt("pt_count", 26)};
final int[] spd = new int[]{prefs.getInt("pt_speed", 10)};
final int[] lnk = new int[]{prefs.getInt("pt_link", 65)};
final int[] sz = new int[]{prefs.getInt("pt_size", 32)};
final int[] col = new int[]{prefs.getInt("pt_color", Color.parseColor("#6366F1"))};

final Button btnToggle = new Button(MainActivity.this);
btnToggle.setText(isOn[0] ? "Выкл частицы (сейчас АКТИВНЫ)" : "Вкл частицы (сейчас ВЫКЛЮЧЕНЫ)");
btnToggle.setTextColor(Color.WHITE);
btnToggle.setBackground(makeCardBg(isOn[0] ? "#064E3B" : "#3F1D2E", isOn[0] ? "#10B981" : "#F43F5E", 5));
box.addView(btnToggle);

final Runnable liveUpdate = new Runnable() {
@Override
public void run() {
prefs.edit()
.putBoolean("particles_on", isOn[0])
.putInt("pt_count", cnt[0])
.putInt("pt_speed", spd[0])
.putInt("pt_link", lnk[0])
.putInt("pt_size", sz[0])
.putInt("pt_color", col[0])
.apply();
particlesView.applyConfig(isOn[0], cnt[0], spd[0], lnk[0], sz[0], col[0]);
for (int i = 0; i < tabs.size(); i++) applyWebBg(tabs.get(i).webView);
}
};

btnToggle.setOnClickListener(new View.OnClickListener() {
@Override
public void onClick(View v) {
isOn[0] = !isOn[0];
btnToggle.setText(isOn[0] ? "Выкл частицы (сейчас АКТИВНЫ)" : "Вкл частицы (сейчас ВЫКЛЮЧЕНЫ)");
btnToggle.setBackground(makeCardBg(isOn[0] ? "#064E3B" : "#3F1D2E", isOn[0] ? "#10B981" : "#F43F5E", 5));
liveUpdate.run();
injectPanel(getActiveWebView());
}
});

addSlider(box, "Количество точек", cnt[0], 5, 80, new ValueCallback<Integer>() {
@Override public void onReceiveValue(Integer v) { cnt[0] = v; liveUpdate.run(); }
});
addSlider(box, "Скорость движения", spd[0], 1, 35, new ValueCallback<Integer>() {
@Override public void onReceiveValue(Integer v) { spd[0] = v; liveUpdate.run(); }
});
addSlider(box, "Связь между точками (дистанция)", lnk[0], 0, 160, new ValueCallback<Integer>() {
@Override public void onReceiveValue(Integer v) { lnk[0] = v; liveUpdate.run(); }
});
addSlider(box, "Размер точек", sz[0], 10, 80, new ValueCallback<Integer>() {
@Override public void onReceiveValue(Integer v) { sz[0] = v; liveUpdate.run(); }
});

TextView lblCol = new TextView(MainActivity.this);
lblCol.setText("\nЦвет частиц и связей:");
lblCol.setTextColor(Color.parseColor("#94A3B8"));
lblCol.setTextSize(12);
box.addView(lblCol);

LinearLayout colorRow = new LinearLayout(MainActivity.this);
colorRow.setOrientation(LinearLayout.HORIZONTAL);
colorRow.setGravity(Gravity.CENTER);
colorRow.setPadding(0, 12, 0, 4);

String[] palette = new String[]{"#6366F1", "#10B981", "#06B6D4", "#F59E0B", "#EC4899", "#71717A", "#E2E8F0"};
for (int i = 0; i < palette.length; i++) {
final int cVal = Color.parseColor(palette[i]);
View swatch = new View(MainActivity.this);
LinearLayout.LayoutParams slp = new LinearLayout.LayoutParams(dp(34), dp(34));
slp.setMargins(dp(5), 0, dp(5), 0);
swatch.setLayoutParams(slp);
GradientDrawable sgd = new GradientDrawable();
sgd.setShape(GradientDrawable.OVAL);
sgd.setColor(cVal);
sgd.setStroke(dp(2), Color.parseColor("#3F3F50"));
swatch.setBackground(sgd);
swatch.setOnClickListener(new View.OnClickListener() {
@Override
public void onClick(View v) { col[0] = cVal; liveUpdate.run(); }
});
colorRow.addView(swatch);
}
box.addView(colorRow);

AlertDialog dlg = new AlertDialog.Builder(MainActivity.this, android.R.style.Theme_DeviceDefault_Dialog_Alert)
.setTitle("Настройки частиц (Particles)")
.setView(sv)
.create();
dlg.show();
styleDialogWindow(dlg);
}
});
}

private void addSlider(LinearLayout parent, final String title, int current, final int min, int max, final ValueCallback<Integer> onChange) {
final TextView tv = new TextView(MainActivity.this);
tv.setText("\n" + title + ": " + current);
tv.setTextColor(Color.parseColor("#CBD5E1"));
tv.setTextSize(12);
parent.addView(tv);

SeekBar sb = new SeekBar(MainActivity.this);
sb.setMax(max - min);
sb.setProgress(Math.max(0, current - min));
sb.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
@Override
public void onProgressChanged(SeekBar seekBar, int progress, boolean fromUser) {
int val = min + progress;
tv.setText("\n" + title + ": " + val);
if (fromUser) onChange.onReceiveValue(val);
}
@Override public void onStartTrackingTouch(SeekBar seekBar) {}
@Override public void onStopTrackingTouch(SeekBar seekBar) {}
});
parent.addView(sb);
}

@JavascriptInterface
public void syncHistory(String firstQ, String body) {
historyMgr.saveOrUpdateSession(ownerTab.sessionId, firstQ, body);
}

@JavascriptInterface
public void openHistory() {
historyMgr.openHistoryDialog(new Runnable() {
@Override
public void run() {
runOnUiThread(new Runnable() {
@Override
public void run() { addNewTab(String.valueOf(System.currentTimeMillis()), getStartUrl(), true); }
});
}
});
}

@JavascriptInterface
public void newTab() {
runOnUiThread(new Runnable() {
@Override
public void run() { addNewTab(String.valueOf(System.currentTimeMillis()), getStartUrl(), true); }
});
}

@JavascriptInterface
public void closeTab() {
runOnUiThread(new Runnable() {
@Override
public void run() { closeCurrentTab(); }
});
}

@JavascriptInterface
public void openTransferDialog() {
runOnUiThread(new Runnable() {
@Override
public void run() {
ScrollView sv = new ScrollView(MainActivity.this);
LinearLayout box = new LinearLayout(MainActivity.this);
box.setOrientation(LinearLayout.VERTICAL);
box.setPadding(24, 18, 24, 22);
sv.addView(box);

TextView lblTr = new TextView(MainActivity.this);
lblTr.setText("Текст запроса для переноса контекста в новый чат:");
lblTr.setTextColor(Color.parseColor("#94A3B8"));
lblTr.setTextSize(12);
box.addView(lblTr);

final EditText editTr = new EditText(MainActivity.this);
editTr.setText(prefs.getString("transfer_prompt", DEFAULT_TRANSFER));
editTr.setTextColor(Color.WHITE);
editTr.setBackground(makeCardBg("#14141C", "#2E2E3E", 5));
editTr.setPadding(16, 12, 16, 12);
editTr.setTextSize(12);
editTr.setMinLines(6);
editTr.setMaxLines(10);
editTr.setGravity(Gravity.TOP | Gravity.START);
box.addView(editTr);

LinearLayout btnRow = new LinearLayout(MainActivity.this);
btnRow.setOrientation(LinearLayout.HORIZONTAL);
btnRow.setGravity(Gravity.END);
btnRow.setPadding(0, 18, 0, 0);

Button btnSave = new Button(MainActivity.this);
btnSave.setText("Сохранить");
btnSave.setTextColor(Color.WHITE);
btnSave.setBackground(makeCardBg("#1E293B", "#475569", 5));
LinearLayout.LayoutParams bLp1 = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
bLp1.setMargins(0, 0, 12, 0);
btnSave.setLayoutParams(bLp1);

Button btnInsert = new Button(MainActivity.this);
btnInsert.setText("Вставить промпт");
btnInsert.setTextColor(Color.WHITE);
btnInsert.setBackground(makeCardBg("#064E3B", "#10B981", 5));

btnRow.addView(btnSave);
btnRow.addView(btnInsert);
box.addView(btnRow);

final AlertDialog dlg = new AlertDialog.Builder(MainActivity.this, android.R.style.Theme_DeviceDefault_Dialog_Alert)
.setTitle("Перенос чата (Сжатие)")
.setView(sv)
.create();

btnSave.setOnClickListener(new View.OnClickListener() {
@Override
public void onClick(View v) {
prefs.edit().putString("transfer_prompt", editTr.getText().toString()).apply();
dlg.dismiss();
showToast("Текст переноса сохранен!");
}
});

btnInsert.setOnClickListener(new View.OnClickListener() {
@Override
public void onClick(View v) {
String val = editTr.getText().toString();
prefs.edit().putString("transfer_prompt", val).apply();
dlg.dismiss();
insertTextToWeb(val);
}
});

dlg.show();
styleDialogWindow(dlg);
}
});
}

@JavascriptInterface
public void copyAndInsert(final String text) {
runOnUiThread(new Runnable() {
@Override
public void run() { insertTextToWeb(text); }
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

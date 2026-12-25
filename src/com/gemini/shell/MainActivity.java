package com.gemini.shell;
import android.Manifest;
import android.app.*;
import android.content.*;
import android.content.pm.PackageManager;
import android.graphics.Color;
import android.os.*;
import android.view.*;
import android.webkit.*;
import android.widget.*;
import java.io.File;
import java.text.SimpleDateFormat;
import java.util.*;

public class MainActivity extends Activity {
private WebView webView;
private SharedPreferences prefs;
private ChatHistoryManager historyMgr;
private String currentSessionId = String.valueOf(System.currentTimeMillis());
private static final String DEFAULT_URL = "https://www.google.com/search?udm=50PLACEHOLDER_URLcs=1PLACEHOLDER_URLq=+";
private static final String DEFAULT_PROMPT = "ПРАВИЛА ОТВЕТА И СБОРКИ:\n1. Пиши весь код максимально компактно (минифицированно, без лишних отступов, пробелов и пустых строк).\n2. Сборка APK идет в Termux на Android 9 (Java 21) без Gradle:\n- Ресурсы aapt2 компилируются с -I /system/framework/framework-res.apk (сначала aapt2 compile --dir res -o build/res.zip)\n- Классы javac компилируются с -classpath android.jar (урезанный 3.14 МБ)\n- В Java запрещены лямбда-выражения (() ->), используй только анонимные классы (new Runnable()), т.к. в android.jar нет MethodHandles.\n- API 26+ методы (NotificationChannel, startForegroundService) вызывать через Reflection.\n- Длинные URL в bash склеивай по частям.";

@Override
protected void onCreate(Bundle savedInstanceState) {
super.onCreate(savedInstanceState);
Intent svc = new Intent(this, KeepAliveService.class);
try { getClass().getMethod("startForegroundService", Intent.class).invoke(this, svc); } catch (Exception e) { startService(svc); }
requestWindowFeature(Window.FEATURE_NO_TITLE);
getWindow().getDecorView().setBackgroundColor(Color.BLACK);
if (Build.VERSION.SDK_INT >= 21) {
getWindow().setStatusBarColor(Color.BLACK);
getWindow().setNavigationBarColor(Color.BLACK);
}
if (Build.VERSION.SDK_INT >= 23) {
if (checkSelfPermission(Manifest.permission.WRITE_EXTERNAL_STORAGE) != PackageManager.PERMISSION_GRANTED) {
requestPermissions(new String[]{Manifest.permission.WRITE_EXTERNAL_STORAGE, Manifest.permission.READ_EXTERNAL_STORAGE}, 101);
}
}
prefs = getSharedPreferences("GeminiShellPrefs", MODE_PRIVATE);
historyMgr = new ChatHistoryManager(this);
FrameLayout root = new FrameLayout(this);
root.setBackgroundColor(Color.BLACK);
webView = new WebView(this);
webView.setBackgroundColor(Color.BLACK);
webView.setVisibility(View.INVISIBLE);
root.addView(webView);
setContentView(root);
WebSettings s = webView.getSettings();
s.setJavaScriptEnabled(true);
s.setDomStorageEnabled(true);
s.setDatabaseEnabled(true);
s.setCacheMode(WebSettings.LOAD_DEFAULT);
s.setUseWideViewPort(true);
s.setLoadWithOverviewMode(true);
s.setUserAgentString("Mozilla/5.0 (Linux; Android 10; K) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/124.0.0.0 Mobile Safari/537.36");
CookieManager cm = CookieManager.getInstance();
cm.setAcceptCookie(true);
cm.setAcceptThirdPartyCookies(webView, true);
cm.setCookie("https://google.com", "PREF=f6=400; path=/; domain=.google.com");
webView.setLayerType(View.LAYER_TYPE_HARDWARE, null);
webView.addJavascriptInterface(new WebAppInterface(this), "AndroidBridge");
webView.setWebChromeClient(new WebChromeClient());
webView.setWebViewClient(new WebViewClient() {
@Override public void onPageStarted(WebView v, String u, android.graphics.Bitmap f) { super.onPageStarted(v, u, f); injectPanel(); }
@Override public void onPageFinished(WebView v, String u) { super.onPageFinished(v, u); injectPanel(); webView.setVisibility(View.VISIBLE); }
@Override public void doUpdateVisitedHistory(WebView v, String u, boolean r) { super.doUpdateVisitedHistory(v, u, r); injectPanel(); }
});
String url = prefs.getString("start_url", DEFAULT_URL);
if (!url.contains("cs=1")) url += (url.contains("?") ? "&" : "?") + "cs=1";
webView.loadUrl(url);
}

private void injectPanel() {
boolean pOn = prefs.getBoolean("particles_on", true);
String js = "(function(){window.gsParticlesOn=" + pOn + ";function apply(){var h=document.head||document.documentElement;if(h){var st=document.getElementById('gshell-dark');if(!st){st=document.createElement('style');st.id='gshell-dark';h.appendChild(st);}var hideTop='header,#searchform,.sfbg,#top_nav,#hdtb,[role=\"navigation\"],[role=\"tablist\"],.zGVn2e,.gb_Jd{display:none!important;height:0!important;overflow:hidden!important;}body{padding-top:6px!important;}';var bgCss=window.gsParticlesOn?'html,body{background:#000000!important;}main,section,article,#rcnt,#center_col,#cnt,#appbar{background:transparent!important;background-color:transparent!important;}pre,code{background:rgba(15,15,20,0.82)!important;}':'html,body{background:#000000!important;}';st.innerHTML=':root{color-scheme:dark!important;}'+hideTop+bgCss+'#gshell-dot,#gshell-panel,.gs-btn{-webkit-tap-highlight-color:transparent!important;outline:none!important;user-select:none!important;}#gshell-dot,#gshell-panel{transition:transform 0.22s cubic-bezier(0.2,0.8,0.2,1),opacity 0.2s ease!important;}.gs-btn{transition:transform 0.1s ease!important;}.gs-btn:active,#gshell-dot:active{transform:scale(0.86)!important;}';}if(!document.body)return;document.querySelectorAll('a,div,span').forEach(function(el){var tx=(el.innerText||'').trim();if(tx==='Картинки'||tx==='Видео'||tx==='Авиабилеты'||tx==='Покупки'){var r=el.getBoundingClientRect();if(r.top>=0&&r.top<150){var bar=el.closest('header,nav,.T47uwc,.crJ18e')||el.parentElement.parentElement.parentElement;if(bar&&bar.id!=='gshell-wrap')bar.style.display='none';}}});var cv=document.getElementById('gshell-canvas');if(window.gsParticlesOn&&!cv){cv=document.createElement('canvas');cv.id='gshell-canvas';cv.style.cssText='position:fixed;top:0;left:0;width:100vw;height:100vh;z-index:0;pointer-events:none;';document.body.prepend(cv);var ctx=cv.getContext('2d'),w,ht,pts=new Array();function rs(){w=cv.width=window.innerWidth;ht=cv.height=window.innerHeight;}rs();window.addEventListener('resize',rs);for(var i=0;i<26;i++)pts.push({x:Math.random()*w,y:Math.random()*ht,vx:(Math.random()-0.5)*0.45,vy:(Math.random()-0.5)*0.45});function loop(){if(!window.gsParticlesOn){if(cv)cv.remove();return;}ctx.clearRect(0,0,w,ht);for(var i=0;i<pts.length;i++){var a=pts.at(i);a.x+=a.vx;a.y+=a.vy;if(a.x<0||a.x>w)a.vx*=-1;if(a.y<0||a.y>ht)a.vy*=-1;ctx.fillStyle='rgba(148,163,184,0.55)';ctx.beginPath();ctx.arc(a.x,a.y,1.6,0,6.28);ctx.fill();for(var j=i+1;j<pts.length;j++){var b=pts.at(j),dx=a.x-b.x,dy=a.y-b.y,d=dx*dx+dy*dy;if(d<11000){ctx.strokeStyle='rgba(99,102,241,'+(0.22*(1-d/11000))+')';ctx.lineWidth=0.8;ctx.beginPath();ctx.moveTo(a.x,a.y);ctx.lineTo(b.x,b.y);ctx.stroke();}}}requestAnimationFrame(loop);}loop();}else if(!window.gsParticlesOn&&cv){cv.remove();}if(document.getElementById('gshell-wrap'))return;var wrap=document.createElement('div');wrap.id='gshell-wrap';var dot=document.createElement('div');dot.id='gshell-dot';dot.style.cssText='position:fixed;top:50%;right:6px;transform:translateY(-50%);z-index:2147483647;width:36px;height:36px;border-radius:50%;background:radial-gradient(circle at 35% 30%,#333338,#08080a 75%);box-shadow:0 4px 14px rgba(0,0,0,0.95),inset 0 1px 2px rgba(255,255,255,0.22);cursor:pointer;';var p=document.createElement('div');p.id='gshell-panel';p.style.cssText='position:fixed;top:50%;right:6px;transform:translate(130%,-50%);z-index:2147483647;display:flex;flex-direction:column;gap:8px;background:rgba(12,12,15,0.96);padding:8px;border-radius:20px;border:1px solid #262626;box-shadow:0 8px 24px rgba(0,0,0,0.95);opacity:0;pointer-events:none;';function openP(){p.style.transform='translate(0,-50%)';p.style.opacity='1';p.style.pointerEvents='auto';dot.style.transform='translate(150%,-50%)';dot.style.opacity='0';}function closeP(){p.style.transform='translate(130%,-50%)';p.style.opacity='0';p.style.pointerEvents='none';dot.style.transform='translate(0,-50%)';dot.style.opacity='1';}dot.onclick=function(e){e.stopPropagation();openP();};document.addEventListener('touchstart',function(e){if(!p.contains(e.target)&&e.target!==dot)closeP();},{passive:true});document.addEventListener('click',function(e){if(!p.contains(e.target)&&e.target!==dot)closeP();});function svgIcon(paths){return '<svg xmlns=\"http://w3.org\" width=\"38\" height=\"38\" viewBox=\"0 0 24 24\" fill=\"none\" stroke=\"#ffffff\" stroke-width=\"1.8\" stroke-linecap=\"round\" stroke-linejoin=\"round\" style=\"display:block;\">'+paths+'</svg>';}var icSet=svgIcon('<path d=\"M10.325 4.317c.426 -1.756 2.924 -1.756 3.35 0a1.724 1.724 0 0 0 2.573 1.066c1.543 -.94 3.31 .826 2.37 2.37a1.724 1.724 0 0 0 1.065 2.572c1.756 .426 1.756 2.924 0 3.35a1.724 1.724 0 0 0 -1.066 2.573c.94 1.543 -.826 3.31 -2.37 2.37a1.724 1.724 0 0 0 -2.572 1.065c-.426 1.756 -2.924 1.756 -3.35 0a1.724 1.724 0 0 0 -2.573 -1.066c-1.543 .94 -3.31 -.826 -2.37 -2.37a1.724 1.724 0 0 0 -1.065 -2.572c-1.756 -.426 -1.756 -2.924 0 -3.35a1.724 1.724 0 0 0 1.066 -2.573c-.94 -1.543 .826 -3.31 2.37 -2.37c1 .608 2.296 .07 2.572 -1.065z\"/><path d=\"M9 12a3 3 0 1 0 6 0a3 3 0 0 0 -6 0\"/>');var icSave=svgIcon('<path d=\"M12 8l0 4l2 2\"/><path d=\"M3.05 11a9 9 0 1 1 .5 4m-.5 5v-5h5\"/>');var icZip=svgIcon('<path d=\"M5 9l4 0l0 -4\"/><path d=\"M3 3l6 6\"/><path d=\"M5 15l4 0l0 4\"/><path d=\"M3 21l6 -6\"/><path d=\"M19 9l-4 0l0 -4\"/><path d=\"M15 9l6 -6\"/><path d=\"M19 15l-4 0l0 4\"/><path d=\"M15 15l6 6\"/>');var icRam=svgIcon('<path d=\"M4 7l16 0\"/><path d=\"M10 11l0 6\"/><path d=\"M14 11l0 6\"/><path d=\"M5 7l1 12a2 2 0 0 0 2 2h8a2 2 0 0 0 2 -2l1 -12\"/><path d=\"M9 7v-3a1 1 0 0 1 1 -1h4a1 1 0 0 1 1 1v3\"/>');function btn(svg,bg,fn){var b=document.createElement('button');b.type='button';b.className='gs-btn';b.innerHTML=svg;b.style.cssText='background:'+bg+';border:none;border-radius:14px;width:52px;height:52px;padding:0;margin:0;display:flex;align-items:center;justify-content:center;box-shadow:0 3px 10px rgba(0,0,0,0.7);cursor:pointer;';b.onclick=function(e){e.preventDefault();e.stopPropagation();setTimeout(function(){closeP();fn();},110);};return b;}p.appendChild(btn(icSet,'#3b1d75',function(){AndroidBridge.openSettings(window.location.href);}));p.appendChild(btn(icSave,'#172554',function(){AndroidBridge.openHistory();}));p.appendChild(btn(icZip,'#064e3b',function(){var t='Бро, этот чат уже сильно тормозит, поэтому мы переезжаем в новый чистый чат. Сформируй, пожалуйста, одним компактным bash-блоком для Termux файл AI_CONTEXT.md в корне нашего текущего проекта и сразу запушь его в мой репозиторий на GitHub (аккаунт b0HDJ0PH0). Внутри подробно распиши: 1) Цель, архитектуру, все файлы и текущий этап. 2) Мою среду (Android 9, Root, Termux, сборка без Gradle с урезанным android.jar и системным framework-res.apk, Java 21 без лямбд, API 26+ через Reflection, компактный код без лишних отступов). 3) Все решенные баги. 4) Пуш на GitHub через printf и токен через su. Выдай только один готовый bash-блок (cat << EOF > AI_CONTEXT.md, git add, commit, push) без лишнего текста!';AndroidBridge.copyAndInsert(t);}));p.appendChild(btn(icRam,'#7f1d1d',function(){AndroidBridge.clearMemory();}));wrap.appendChild(dot);wrap.appendChild(p);document.body.appendChild(wrap);}apply();if(!window.gshellTimer){window.gshellTimer=setInterval(function(){apply();try{var fq='';var out=new Array();document.querySelectorAll('span,div').forEach(function(el){if(el.getAttribute('jsname')==='y5v2y'){var t=el.innerText.trim();if(!fq)fq=t;out.push('🧑 ТЫ:\\n'+t);}else if(el.getAttribute('data-container-id')==='main-col'){var cl=el.cloneNode(true);cl.querySelectorAll('.ZIumpf,.tHaXU,button,svg').forEach(function(x){x.remove();});out.push('🤖 GEMINI:\\n'+cl.innerText.trim());}});if(out.length>0){AndroidBridge.syncHistory(fq,out.join('\\n\\n────────────────────\\n\\n'));}}catch(e){}},3000);}})();";
webView.evaluateJavascript(js, null);
}

private void insertTextToWeb(final String text) {
ClipboardManager cb = (ClipboardManager) getSystemService(Context.CLIPBOARD_SERVICE);
cb.setPrimaryClip(ClipData.newPlainText("Prompt", text));
String js = "(function(){var list=document.querySelectorAll('textarea, input, div');for(var i=list.length-1;i>=0;i--){var el=list.item(i);if(el.tagName==='TEXTAREA'||el.isContentEditable){el.click();el.focus();break;}}})();";
webView.evaluateJavascript(js, new ValueCallback<String>() {
@Override public void onReceiveValue(String v) {
webView.postDelayed(new Runnable() {
@Override public void run() {
webView.dispatchKeyEvent(new KeyEvent(KeyEvent.ACTION_DOWN, KeyEvent.KEYCODE_PASTE));
webView.dispatchKeyEvent(new KeyEvent(KeyEvent.ACTION_UP, KeyEvent.KEYCODE_PASTE));
}
}, 150);
}
});
Toast.makeText(this, "Вставлено из буфера!", Toast.LENGTH_SHORT).show();
}

public class WebAppInterface {
Context mContext;
WebAppInterface(Context c) { mContext = c; }
private void showToast(final String msg) {
runOnUiThread(new Runnable() { @Override public void run() { Toast.makeText(mContext, msg, Toast.LENGTH_LONG).show(); } });
}

@JavascriptInterface
public void openSettings(final String currentUrl) {
runOnUiThread(new Runnable() {
@Override
public void run() {
LinearLayout box = new LinearLayout(MainActivity.this);
box.setOrientation(LinearLayout.VERTICAL);
box.setBackgroundColor(Color.BLACK);
box.setPadding(24, 16, 24, 16);
final CheckBox cbPart = new CheckBox(MainActivity.this);
cbPart.setText("Частицы на фоне (Particles)");
cbPart.setTextColor(Color.WHITE);
cbPart.setChecked(prefs.getBoolean("particles_on", true));
box.addView(cbPart);
TextView lblUrl = new TextView(MainActivity.this);
lblUrl.setText("\nСтартовая ссылка чата:");
lblUrl.setTextColor(Color.LTGRAY);
lblUrl.setTextSize(12);
box.addView(lblUrl);
final EditText editUrl = new EditText(MainActivity.this);
editUrl.setText(prefs.getString("start_url", DEFAULT_URL));
editUrl.setTextColor(Color.WHITE);
editUrl.setBackgroundColor(Color.parseColor("#141414"));
editUrl.setTextSize(12);
editUrl.setSingleLine(true);
box.addView(editUrl);
Button btnUseCurrent = new Button(MainActivity.this);
btnUseCurrent.setText("Подставить текущую открытую ссылку");
btnUseCurrent.setTextColor(Color.WHITE);
btnUseCurrent.setBackgroundColor(Color.parseColor("#222222"));
btnUseCurrent.setTextSize(11);
btnUseCurrent.setOnClickListener(new View.OnClickListener() {
@Override public void onClick(View v) { editUrl.setText(currentUrl); }
});
box.addView(btnUseCurrent);
TextView lblPr = new TextView(MainActivity.this);
lblPr.setText("\nМои правила и промпт:");
lblPr.setTextColor(Color.LTGRAY);
lblPr.setTextSize(12);
box.addView(lblPr);
final EditText edit = new EditText(MainActivity.this);
edit.setText(prefs.getString("custom_prompt", DEFAULT_PROMPT));
edit.setTextColor(Color.WHITE);
edit.setBackgroundColor(Color.parseColor("#141414"));
edit.setTextSize(12);
edit.setMinLines(6);
edit.setMaxLines(10);
edit.setGravity(Gravity.TOP | Gravity.START);
box.addView(edit);
AlertDialog dlg = new AlertDialog.Builder(MainActivity.this, android.R.style.Theme_DeviceDefault_Dialog_Alert)
.setTitle("Настройки и Промпт")
.setView(box)
.setPositiveButton("Вставить промпт", new DialogInterface.OnClickListener() {
@Override public void onClick(DialogInterface d, int w) {
String val = edit.getText().toString();
prefs.edit().putBoolean("particles_on", cbPart.isChecked()).putString("custom_prompt", val).putString("start_url", editUrl.getText().toString().trim()).apply();
injectPanel();
insertTextToWeb(val);
}
})
.setNeutralButton("Сохранить", new DialogInterface.OnClickListener() {
@Override public void onClick(DialogInterface d, int w) {
prefs.edit().putBoolean("particles_on", cbPart.isChecked()).putString("custom_prompt", edit.getText().toString()).putString("start_url", editUrl.getText().toString().trim()).apply();
injectPanel();
showToast("Настройки сохранены!");
}
})
.setNegativeButton("Закрыть", null)
.create();
if (dlg.getWindow() != null) dlg.getWindow().setBackgroundDrawableResource(android.R.color.black);
dlg.show();
}
});
}

@JavascriptInterface
public void syncHistory(String firstQ, String body) {
historyMgr.saveOrUpdateSession(currentSessionId, firstQ, body);
}

@JavascriptInterface
public void openHistory() {
historyMgr.openHistoryDialog(new Runnable() {
@Override public void run() {
currentSessionId = String.valueOf(System.currentTimeMillis());
String url = prefs.getString("start_url", DEFAULT_URL);
if (!url.contains("cs=1")) url += (url.contains("?") ? "&" : "?") + "cs=1";
webView.loadUrl(url);
Toast.makeText(MainActivity.this, "Открыт новый чистый чат!", Toast.LENGTH_SHORT).show();
}
});
}

@JavascriptInterface
public void saveArchive() {
runOnUiThread(new Runnable() {
@Override
public void run() {
try {
File dir = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS);
if (!dir.exists()) dir.mkdirs();
String ts = new SimpleDateFormat("yyyyMMdd_HHmmss", Locale.getDefault()).format(new Date());
String path = new File(dir, "Gemini_Chat_" + ts + ".mht").getAbsolutePath();
webView.saveWebArchive(path, false, new ValueCallback<String>() {
@Override public void onReceiveValue(String val) {
if (val != null) Toast.makeText(mContext, "Архив сохранен: Download/Gemini_Chat_" + ts + ".mht", Toast.LENGTH_LONG).show();
else Toast.makeText(mContext, "Ошибка сохранения .mht!", Toast.LENGTH_LONG).show();
}
});
} catch (Exception e) { showToast("Ошибка доступа к памяти!"); }
}
});
}

@JavascriptInterface
public void copyAndInsert(final String text) {
runOnUiThread(new Runnable() { @Override public void run() { insertTextToWeb(text); } });
}

@JavascriptInterface
public void clearMemory() {
runOnUiThread(new Runnable() {
@Override public void run() {
webView.clearCache(true);
System.gc();
Toast.makeText(mContext, "Кэш очищен!", Toast.LENGTH_SHORT).show();
}
});
}
}

@Override
public void onBackPressed() {
if (webView.canGoBack()) webView.goBack();
else super.onBackPressed();
}
}

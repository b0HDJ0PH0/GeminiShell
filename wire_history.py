p = "/data/data/com.termux/files/home/GeminiShell/src/com/gemini/shell/MainActivity.java"
with open(p, "r") as f:
    s = f.read()

s = s.replace("private SharedPreferences prefs;", "private SharedPreferences prefs;\nprivate ChatHistoryManager historyMgr;\nprivate String currentSessionId = String.valueOf(System.currentTimeMillis());")
s = s.replace("prefs = getSharedPreferences(\"GeminiShellPrefs\", MODE_PRIVATE);", "prefs = getSharedPreferences(\"GeminiShellPrefs\", MODE_PRIVATE);\nhistoryMgr = new ChatHistoryManager(this);")

# Меняем иконку дискеты на иконку истории (Tabler history) и действие кнопки
old_save_js = "AndroidBridge.saveArchive();"
new_hist_js = "AndroidBridge.openHistory();"
s = s.replace(old_save_js, new_hist_js)

old_icon = "var icSave=svgIcon('<path d=\\\"M6 4h10l4 4v10a2 2 0 0 1 -2 2h-12a2 2 0 0 1 -2 -2v-12a2 2 0 0 1 2 -2\\\"/><path d=\\\"M12 14m-2 0a2 2 0 1 0 4 0a2 2 0 1 0 -4 0\\\"/><path d=\\\"M14 4l0 4l-6 0l0 -4\\\"/>');"
new_icon = "var icSave=svgIcon('<path d=\\\"M12 8l0 4l2 2\\\"/><path d=\\\"M3.05 11a9 9 0 1 1 .5 4m-.5 5v-5h5\\\"/>');"
s = s.replace(old_icon, new_icon)

# Добавляем авто-парсер истории в таймер apply()
old_timer = "if(!window.gshellTimer){window.gshellTimer=setInterval(apply,1000);}"
auto_sync = "if(!window.gshellTimer){window.gshellTimer=setInterval(function(){apply();try{var qs=document.querySelectorAll('span');var fq='';var out=new Array();var all=document.querySelectorAll('span,div');all.forEach(function(el){if(el.getAttribute('jsname')==='y5v2y'){var t=el.innerText.trim();if(!fq)fq=t;out.push('🧑 ТЫ:\\n'+t);}else if(el.getAttribute('data-container-id')==='main-col'){var cl=el.cloneNode(true);cl.querySelectorAll('.ZIumpf,.tHaXU,button,svg').forEach(function(x){x.remove();});out.push('🤖 GEMINI:\\n'+cl.innerText.trim());}});if(out.length>0){AndroidBridge.syncHistory(fq,out.join('\\n\\n────────────────────\\n\\n'));}}catch(e){}},3000);}"
s = s.replace(old_timer, auto_sync)

# Добавляем методы в WebAppInterface
old_method = "public void saveArchive() {"
new_methods = """@JavascriptInterface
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
public void saveArchive() {"""

s = s.replace("@JavascriptInterface\n" + old_method, new_methods)

with open(p, "w") as f:
    f.write(s)

package com.gemini.shell;
import android.app.*;
import android.content.*;
import android.graphics.Color;
import android.view.*;
import android.widget.*;
import org.json.*;
import java.io.*;
import java.text.SimpleDateFormat;
import java.util.*;

public class ChatHistoryManager {
private final Activity act;
private final File dbFile;

public ChatHistoryManager(Activity a) {
this.act = a;
this.dbFile = new File(a.getFilesDir(), "chats_history.json");
}

private JSONArray loadAll() {
try {
if (!dbFile.exists()) return new JSONArray();
FileInputStream fis = new FileInputStream(dbFile);
byte[] b = new byte[(int) dbFile.length()];
fis.read(b);
fis.close();
return new JSONArray(new String(b, "UTF-8"));
} catch (Exception e) { return new JSONArray(); }
}

private void saveAll(JSONArray arr) {
try {
FileOutputStream fos = new FileOutputStream(dbFile);
fos.write(arr.toString().getBytes("UTF-8"));
fos.close();
} catch (Exception ignored) {}
}

public void saveOrUpdateSession(String sessionId, String firstQuery, String fullBody) {
if (fullBody == null || fullBody.trim().length() < 10) return;
try {
JSONArray arr = loadAll();
int idx = -1;
for (int i = 0; i < arr.length(); i++) {
if (sessionId.equals(arr.getJSONObject(i).optString("id"))) { idx = i; break; }
}
String ts = new SimpleDateFormat("dd.MM HH:mm", Locale.getDefault()).format(new Date());
if (idx == -1) {
JSONObject obj = new JSONObject();
obj.put("id", sessionId);
String title = (firstQuery != null && firstQuery.trim().length() > 0) ? firstQuery.trim() : "Диалог от " + ts;
if (title.length() > 45) title = title.substring(0, 45) + "...";
obj.put("title", title);
obj.put("date", ts);
obj.put("body", fullBody);
JSONArray next = new JSONArray();
next.put(obj);
for (int i = 0; i < arr.length(); i++) next.put(arr.getJSONObject(i));
saveAll(next);
} else {
JSONObject obj = arr.getJSONObject(idx);
obj.put("body", fullBody);
obj.put("date", ts);
saveAll(arr);
}
} catch (Exception ignored) {}
}

public void openHistoryDialog(final Runnable onNewChat) {
act.runOnUiThread(new Runnable() {
@Override
public void run() {
final JSONArray arr = loadAll();
LinearLayout root = new LinearLayout(act);
root.setOrientation(LinearLayout.VERTICAL);
root.setBackgroundColor(Color.BLACK);
root.setPadding(20, 16, 20, 16);

Button btnNew = new Button(act);
btnNew.setText("+ Начать новый чистый чат");
btnNew.setTextColor(Color.WHITE);
btnNew.setBackgroundColor(Color.parseColor("#064e3b"));
btnNew.setOnClickListener(new View.OnClickListener() {
@Override public void onClick(View v) { onNewChat.run(); }
});
root.addView(btnNew);

ScrollView sv = new ScrollView(act);
LinearLayout list = new LinearLayout(act);
list.setOrientation(LinearLayout.VERTICAL);
list.setPadding(0, 16, 0, 0);
sv.addView(list);
root.addView(sv);

final AlertDialog dlg = new AlertDialog.Builder(act, android.R.style.Theme_DeviceDefault_Dialog_Alert)
.setTitle("История диалогов (" + arr.length() + ")")
.setView(root)
.setNegativeButton("Закрыть", null)
.create();

if (arr.length() == 0) {
TextView empty = new TextView(act);
empty.setText("\nПока нет сохраненных диалогов. Начни общение, и они появятся здесь автоматически.");
empty.setTextColor(Color.GRAY);
list.addView(empty);
} else {
for (int i = 0; i < arr.length(); i++) {
final int index = i;
final JSONObject item = arr.optJSONObject(i);
if (item == null) continue;
LinearLayout row = new LinearLayout(act);
row.setOrientation(LinearLayout.VERTICAL);
row.setBackgroundColor(Color.parseColor("#111115"));
row.setPadding(20, 16, 20, 16);
LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
lp.setMargins(0, 0, 0, 12);
row.setLayoutParams(lp);

TextView tvTitle = new TextView(act);
tvTitle.setText(item.optString("title"));
tvTitle.setTextColor(Color.WHITE);
tvTitle.setTextSize(14);
row.addView(tvTitle);

TextView tvDate = new TextView(act);
tvDate.setText(item.optString("date") + "  •  Тап: читать | Долгий тап: ред./удал.");
tvDate.setTextColor(Color.GRAY);
tvDate.setTextSize(11);
row.addView(tvDate);

row.setOnClickListener(new View.OnClickListener() {
@Override public void onClick(View v) { openReader(item.optString("title"), item.optString("body")); }
});

row.setOnLongClickListener(new View.OnLongClickListener() {
@Override public boolean onLongClick(View v) {
dlg.dismiss();
openEditDialog(arr, index, onNewChat);
return true;
}
});
list.addView(row);
}
}
if (dlg.getWindow() != null) dlg.getWindow().setBackgroundDrawableResource(android.R.color.black);
dlg.show();
}
});
}

private void openReader(String title, String body) {
ScrollView sv = new ScrollView(act);
sv.setBackgroundColor(Color.BLACK);
sv.setPadding(24, 20, 24, 20);
TextView tv = new TextView(act);
tv.setText(body);
tv.setTextColor(Color.parseColor("#e5e5e5"));
tv.setTextSize(13);
tv.setTextIsSelectable(true);
sv.addView(tv);
AlertDialog d = new AlertDialog.Builder(act, android.R.style.Theme_DeviceDefault_Dialog_Alert)
.setTitle(title)
.setView(sv)
.setPositiveButton("Закрыть", null)
.create();
if (d.getWindow() != null) d.getWindow().setBackgroundDrawableResource(android.R.color.black);
d.show();
}

private void openEditDialog(final JSONArray arr, final int index, final Runnable onNewChat) {
final JSONObject item = arr.optJSONObject(index);
final EditText ed = new EditText(act);
ed.setText(item.optString("title"));
ed.setTextColor(Color.WHITE);
ed.setBackgroundColor(Color.parseColor("#141414"));
AlertDialog d = new AlertDialog.Builder(act, android.R.style.Theme_DeviceDefault_Dialog_Alert)
.setTitle("Изменить тему диалога")
.setView(ed)
.setPositiveButton("Сохранить", new DialogInterface.OnClickListener() {
@Override public void onClick(DialogInterface dialog, int w) {
try {
item.put("title", ed.getText().toString().trim());
saveAll(arr);
openHistoryDialog(onNewChat);
} catch (Exception ignored) {}
}
})
.setNeutralButton("Удалить диалог", new DialogInterface.OnClickListener() {
@Override public void onClick(DialogInterface dialog, int w) {
JSONArray next = new JSONArray();
for (int i = 0; i < arr.length(); i++) { if (i != index) next.put(arr.optJSONObject(i)); }
saveAll(next);
openHistoryDialog(onNewChat);
}
})
.setNegativeButton("Отмена", null)
.create();
if (d.getWindow() != null) d.getWindow().setBackgroundDrawableResource(android.R.color.black);
d.show();
}
}

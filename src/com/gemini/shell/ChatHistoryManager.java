package com.gemini.shell;
import android.app.*;
import android.content.*;
import android.graphics.*;
import android.graphics.drawable.*;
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

private JSONArray loadAll() {
try {
if (!dbFile.exists()) return new JSONArray();
FileInputStream fis = new FileInputStream(dbFile);
byte[] b = new byte[(int) dbFile.length()];
fis.read(b);
fis.close();
return new JSONArray(new String(b, "UTF-8"));
} catch (Exception e) {
return new JSONArray();
}
}

private void saveAll(JSONArray arr) {
try {
FileOutputStream fos = new FileOutputStream(dbFile);
fos.write(arr.toString().getBytes("UTF-8"));
fos.close();
} catch (Exception ignored) {}
}

private String mergeBodies(String oldBody, String newBody) {
if (oldBody == null || oldBody.trim().isEmpty()) return newBody;
if (newBody == null || newBody.trim().isEmpty()) return oldBody;
String sep = "\n\n────────────────────\n\n";
String[] oldParts = oldBody.split("────────────────────");
String[] newParts = newBody.split("────────────────────");
List<String> merged = new ArrayList<String>();
for (int i = 0; i < oldParts.length; i++) {
String s = oldParts[i].trim();
if (!s.isEmpty() && !merged.contains(s)) merged.add(s);
}
for (int i = 0; i < newParts.length; i++) {
String s = newParts[i].trim();
if (!s.isEmpty() && !merged.contains(s)) merged.add(s);
}
StringBuilder sb = new StringBuilder();
for (int i = 0; i < merged.size(); i++) {
if (i > 0) sb.append(sep);
sb.append(merged.get(i));
}
return sb.toString();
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
String combined = mergeBodies(obj.optString("body", ""), fullBody);
obj.put("body", combined);
obj.put("date", ts);
saveAll(arr);
}
} catch (Exception ignored) {}
}

public void openHistoryDialog(final Runnable onNewChat) {
act.runOnUiThread(new Runnable() {
@Override
public void run() {
LinearLayout root = new LinearLayout(act);
root.setOrientation(LinearLayout.VERTICAL);
root.setPadding(22, 18, 22, 22);

Button btnNew = new Button(act);
btnNew.setText("+ Новая вкладка с чистым чатом");
btnNew.setTextColor(Color.WHITE);
btnNew.setBackground(makeCardBg("#064E3B", "#10B981", 5));
root.addView(btnNew);

ScrollView sv = new ScrollView(act);
final LinearLayout list = new LinearLayout(act);
list.setOrientation(LinearLayout.VERTICAL);
list.setPadding(0, 16, 0, 0);
sv.addView(list);
root.addView(sv);

final AlertDialog dlg = new AlertDialog.Builder(act, android.R.style.Theme_DeviceDefault_Dialog_Alert)
.setTitle("История диалогов")
.setView(root)
.create();

btnNew.setOnClickListener(new View.OnClickListener() {
@Override
public void onClick(View v) { dlg.dismiss(); onNewChat.run(); }
});

final Runnable[] renderRef = new Runnable[1];
renderRef[0] = new Runnable() {
@Override
public void run() {
list.removeAllViews();
final JSONArray arr = loadAll();
dlg.setTitle("История диалогов (" + arr.length() + ")");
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
row.setBackground(makeCardBg("#121218", "#272732", 5));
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
tvDate.setText(item.optString("date") + " • Тап: открыть | Удержание: ред./удал.");
tvDate.setTextColor(Color.parseColor("#94A3B8"));
tvDate.setTextSize(11);
row.addView(tvDate);

row.setOnClickListener(new View.OnClickListener() {
@Override
public void onClick(View v) { openReader(item.optString("title"), item.optString("body")); }
});
row.setOnLongClickListener(new View.OnLongClickListener() {
@Override
public boolean onLongClick(View v) { openEditDialog(arr, index, renderRef[0]); return true; }
});
list.addView(row);
}
}
}
};

renderRef[0].run();
dlg.show();
styleDialogWindow(dlg);
}
});
}

private void openReader(String title, String body) {
ScrollView sv = new ScrollView(act);
sv.setPadding(20, 16, 20, 20);
LinearLayout container = new LinearLayout(act);
container.setOrientation(LinearLayout.VERTICAL);
sv.addView(container);

String[] blocks = body.split("────────────────────");
for (int i = 0; i < blocks.length; i++) {
final String blockText = blocks[i].trim();
if (blockText.isEmpty()) continue;
boolean isUser = blockText.startsWith("🧑");

LinearLayout card = new LinearLayout(act);
card.setOrientation(LinearLayout.VERTICAL);
card.setBackground(makeCardBg(isUser ? "#141824" : "#111116", isUser ? "#2A3654" : "#262630", 5));
card.setPadding(18, 14, 18, 14);
LinearLayout.LayoutParams clp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
clp.setMargins(0, 0, 0, 14);
card.setLayoutParams(clp);

LinearLayout topRow = new LinearLayout(act);
topRow.setOrientation(LinearLayout.HORIZONTAL);
topRow.setGravity(Gravity.CENTER_VERTICAL);

TextView roleLbl = new TextView(act);
roleLbl.setText(isUser ? "🧑 ЗАПРОС" : "🤖 ОТВЕТ GEMINI");
roleLbl.setTextColor(isUser ? Color.parseColor("#60A5FA") : Color.parseColor("#34D399"));
roleLbl.setTextSize(11);
roleLbl.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
topRow.addView(roleLbl);

Button btnCopy = new Button(act);
btnCopy.setText("Копировать");
btnCopy.setTextColor(Color.WHITE);
btnCopy.setTextSize(10);
btnCopy.setPadding(18, 4, 18, 4);
btnCopy.setMinHeight(0);
btnCopy.setMinimumHeight(0);
btnCopy.setBackground(makeCardBg("#1E1E28", "#3F3F50", 5));
btnCopy.setOnClickListener(new View.OnClickListener() {
@Override
public void onClick(View v) {
String clean = blockText.replaceFirst("^(🧑 ТЫ:|🤖 GEMINI:)\\s*", "");
ClipboardManager cb = (ClipboardManager) act.getSystemService(Context.CLIPBOARD_SERVICE);
cb.setPrimaryClip(ClipData.newPlainText("Message", clean));
Toast.makeText(act, "Скопировано в буфер!", Toast.LENGTH_SHORT).show();
}
});
topRow.addView(btnCopy);
card.addView(topRow);

TextView tv = new TextView(act);
String content = blockText.replaceFirst("^(🧑 ТЫ:|🤖 GEMINI:)\\s*", "");
tv.setText(content);
tv.setTextColor(Color.parseColor("#E5E7EB"));
tv.setTextSize(13);
tv.setPadding(0, 8, 0, 0);
tv.setTextIsSelectable(true);
card.addView(tv);

container.addView(card);
}

AlertDialog d = new AlertDialog.Builder(act, android.R.style.Theme_DeviceDefault_Dialog_Alert)
.setTitle(title)
.setView(sv)
.create();
d.show();
styleDialogWindow(d);
}

private void openEditDialog(final JSONArray arr, final int index, final Runnable onUpdated) {
final JSONObject item = arr.optJSONObject(index);
LinearLayout box = new LinearLayout(act);
box.setOrientation(LinearLayout.VERTICAL);
box.setPadding(22, 18, 22, 22);

final EditText ed = new EditText(act);
ed.setText(item.optString("title"));
ed.setTextColor(Color.WHITE);
ed.setPadding(16, 14, 16, 14);
ed.setBackground(makeCardBg("#14141A", "#323240", 5));
box.addView(ed);

LinearLayout btnRow = new LinearLayout(act);
btnRow.setOrientation(LinearLayout.HORIZONTAL);
btnRow.setPadding(0, 16, 0, 0);

Button btnDel = new Button(act);
btnDel.setText("Удалить");
btnDel.setTextColor(Color.WHITE);
btnDel.setBackground(makeCardBg("#7F1D1D", "#EF4444", 5));
btnRow.addView(btnDel);

View spacer = new View(act);
spacer.setLayoutParams(new LinearLayout.LayoutParams(0, 1, 1f));
btnRow.addView(spacer);

Button btnSave = new Button(act);
btnSave.setText("Сохранить");
btnSave.setTextColor(Color.WHITE);
btnSave.setBackground(makeCardBg("#064E3B", "#10B981", 5));
btnRow.addView(btnSave);

box.addView(btnRow);

final AlertDialog d = new AlertDialog.Builder(act, android.R.style.Theme_DeviceDefault_Dialog_Alert)
.setTitle("Изменить тему диалога")
.setView(box)
.create();

btnSave.setOnClickListener(new View.OnClickListener() {
@Override
public void onClick(View v) {
try {
item.put("title", ed.getText().toString().trim());
saveAll(arr);
d.dismiss();
if (onUpdated != null) onUpdated.run();
} catch (Exception ignored) {}
}
});
btnDel.setOnClickListener(new View.OnClickListener() {
@Override
public void onClick(View v) {
JSONArray next = new JSONArray();
for (int i = 0; i < arr.length(); i++) {
if (i != index) next.put(arr.optJSONObject(i));
}
saveAll(next);
d.dismiss();
if (onUpdated != null) onUpdated.run();
}
});

d.show();
styleDialogWindow(d);
}
}

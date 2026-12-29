package ro.ioscc;
import android.animation.ValueAnimator;
import android.bluetooth.*;
import android.content.Intent;
import android.graphics.*;
import android.graphics.drawable.GradientDrawable;
import android.provider.Settings;
import android.text.InputType;
import android.view.*;
import android.view.inputmethod.InputMethodManager;
import android.widget.*;
import androidx.dynamicanimation.animation.DynamicAnimation;
import java.util.*;
import java.util.regex.*;

// Wi-Fi and Bluetooth panels, proportions taken from the reference image.
class Popup extends FrameLayout {
  final PanelService s; final View behind; final float u; final boolean wifi;
  final LinearLayout card, list;

  Popup(PanelService s, View behind, boolean wifi) {
    super(s); this.s = s; this.behind = behind; this.wifi = wifi;
    u = getResources().getDisplayMetrics().widthPixels / 234f;
    setOnClickListener(v -> dismiss());
    card = new LinearLayout(s); card.setOrientation(1); card.setClickable(true);
    GradientDrawable g = new GradientDrawable(); g.setColor(0xE6101012); g.setCornerRadius(24 * u);
    card.setBackground(g); card.setClipToOutline(true);
    LinearLayout head = new LinearLayout(s); head.setOrientation(1); head.setGravity(Gravity.CENTER);
    head.setBackgroundColor(0x55909095);
    ImageView i = new ImageView(s); i.setImageResource(wifi ? R.drawable.i_wifi : R.drawable.i_bt);
    head.addView(i, new LinearLayout.LayoutParams(px(16), px(16)));
    TextView title = text(wifi ? "Wi-Fi" : "Bluetooth", 10.5f, -1);
    title.setGravity(Gravity.CENTER); title.setPadding(0, px(6), 0, 0); head.addView(title);
    card.addView(head, new LinearLayout.LayoutParams(-1, px(61)));
    ScrollView sc = new ScrollView(s);
    list = new LinearLayout(s); list.setOrientation(1); sc.addView(list);
    card.addView(sc, new LinearLayout.LayoutParams(-1, px(178)));
    TextView more = text(wifi ? "Wi-Fi settings..." : "Bluetooth Settings...", 10.5f, -1);
    more.setGravity(Gravity.CENTER); more.setBackgroundColor(0x22909095);
    more.setOnClickListener(v -> settings());
    card.addView(more, new LinearLayout.LayoutParams(-1, px(32)));
    addView(card, new LayoutParams(px(200), -2, Gravity.CENTER));
    card.setScaleX(.6f); card.setScaleY(.6f); card.setAlpha(0);
    card.animate().alpha(1).setDuration(160);
    s.spring(card, DynamicAnimation.SCALE_X, 1); s.spring(card, DynamicAnimation.SCALE_Y, 1);
    blur(0, 40, 220);
    load();
  }
  int px(float v) { return (int) (v * u); }
  void blur(float from, float to, int ms) {
    ValueAnimator a = ValueAnimator.ofFloat(from, to); a.setDuration(ms);
    a.addUpdateListener(x -> {
      float r = (float) x.getAnimatedValue();
      behind.setRenderEffect(r < 1 ? null : RenderEffect.createBlurEffect(r, r, Shader.TileMode.CLAMP));
      behind.setAlpha(1 - r / 80);
    });
    a.start();
  }
  void dismiss() {
    setOnClickListener(null);
    blur(40, 0, 180);
    card.animate().scaleX(.6f).scaleY(.6f).alpha(0).setDuration(180).withEndAction(() -> {
      ViewGroup p = (ViewGroup) getParent(); if (p != null) p.removeView(this);
    });
  }
  void settings() {
    s.close();
    s.startActivity(new Intent(wifi ? Settings.ACTION_WIFI_SETTINGS : Settings.ACTION_BLUETOOTH_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
  }
  TextView text(String t, float size, int color) {
    TextView v = new TextView(s); v.setText(t); v.setTextSize(0, size * u); v.setTextColor(color); return v;
  }
  void row(String name, String sub, boolean checked, String right, Runnable r) {
    LinearLayout l = new LinearLayout(s); l.setGravity(Gravity.CENTER_VERTICAL); l.setPadding(px(8), 0, px(12), 0);
    TextView check = text(checked ? "✓" : "", 12, -1);
    if (wifi) l.addView(check, new LinearLayout.LayoutParams(px(20), -2));
    LinearLayout t = new LinearLayout(s); t.setOrientation(1); t.setPadding(wifi ? 0 : px(4), 0, 0, 0);
    TextView n = text(name, 10, -1); n.setSingleLine(); t.addView(n);
    if (sub != null) t.addView(text(sub, 8.5f, 0xFF8E8E93));
    l.addView(t, new LinearLayout.LayoutParams(0, -2, 1));
    l.addView(text(right, 8.5f, -1));
    if (r != null) { s.jelly(l); l.setOnClickListener(v -> r.run()); }
    list.addView(l, new LinearLayout.LayoutParams(-1, px(32)));
    View line = new View(s); line.setBackgroundColor(0x33FFFFFF);
    LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(-1, 2); p.leftMargin = px(28);
    list.addView(line, p);
  }
  void message(String m) { list.removeAllViews(); row(m, null, false, "", null); }

  void load() {
    if (!Sh.ok()) { message("Pornește Shizuku"); return; }
    message("Se caută...");
    if (wifi) new Thread(() -> {
      Sh.out("cmd wifi start-scan; sleep 2");
      String status = Sh.out("cmd wifi status"), scan = Sh.out("cmd wifi list-scan-results");
      post(() -> networks(status, scan));
    }).start();
    else new Thread(() -> {
      Sh.out("pm grant ro.ioscc android.permission.BLUETOOTH_CONNECT");
      post(this::devices);
    }).start();
  }

  void networks(String status, String scan) {
    Matcher c = Pattern.compile("connected to \"(.*?)\"").matcher(status);
    String current = c.find() ? c.group(1) : null;
    Pattern line = Pattern.compile("^\\s*[0-9a-fA-F:]{17}\\s+\\d+\\s+(-?\\d+)\\S*\\s+\\S+\\s+(.*?)\\s*(\\[.*)$");
    Map<String, String[]> found = new HashMap<>();
    for (String l : scan.split("\n")) {
      Matcher m = line.matcher(l);
      if (!m.find() || m.group(2).isEmpty()) continue;
      String[] old = found.get(m.group(2));
      if (old == null || Integer.parseInt(m.group(1)) > Integer.parseInt(old[0]))
        found.put(m.group(2), new String[]{m.group(1), m.group(3)});
    }
    List<String> names = new ArrayList<>(found.keySet());
    names.sort((a, b) -> a.equals(current) ? -1 : b.equals(current) ? 1
      : Integer.parseInt(found.get(b)[0]) - Integer.parseInt(found.get(a)[0]));
    list.removeAllViews();
    for (String name : names) {
      String flags = found.get(name)[1];
      int rssi = Integer.parseInt(found.get(name)[0]);
      boolean secure = flags.contains("PSK") || flags.contains("SAE") || flags.contains("WEP") || flags.contains("EAP");
      String bars = rssi > -55 ? "▂▄▆" : rssi > -70 ? "▂▄" : "▂";
      row(name, null, name.equals(current), (secure ? "🔒 " : "") + bars, () -> {
        if (name.equals(current)) return;
        if (flags.contains("EAP") || flags.contains("WEP")) settings();
        else if (!secure) connect(name, "open", null);
        else password(name, flags.contains("PSK") ? "wpa2" : "wpa3");
      });
    }
    if (names.isEmpty()) message("Nicio rețea găsită");
  }
  static String q(String v) { return "'" + v.replace("'", "'\\''") + "'"; }
  void connect(String name, String type, String pass) {
    Sh.run("cmd wifi connect-network " + q(name) + " " + type + (pass == null ? "" : " " + q(pass)));
    message("Se conectează...");
    postDelayed(this::load, 3000);
  }
  void password(String name, String type) {
    WindowManager.LayoutParams lp = (WindowManager.LayoutParams) s.panel.getLayoutParams();
    lp.flags &= ~WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE;
    lp.softInputMode = WindowManager.LayoutParams.SOFT_INPUT_ADJUST_PAN;
    s.wm.updateViewLayout(s.panel, lp);
    list.removeAllViews();
    row(name, "Introdu parola", false, "", null);
    EditText e = new EditText(s); e.setTextColor(-1); e.setSingleLine();
    e.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_PASSWORD);
    list.addView(e);
    row("Conectare", null, false, "›", () -> { if (e.length() >= 8) connect(name, type, e.getText().toString()); });
    e.postDelayed(() -> { e.requestFocus(); s.getSystemService(InputMethodManager.class).showSoftInput(e, 0); }, 200);
  }

  void devices() {
    try {
      BluetoothAdapter a = s.getSystemService(BluetoothManager.class).getAdapter();
      list.removeAllViews();
      for (BluetoothDevice d : a.getBondedDevices()) {
        boolean on = false;
        try { on = (boolean) BluetoothDevice.class.getMethod("isConnected").invoke(d); } catch (Exception e) {}
        row(String.valueOf(d.getName()), on ? "Connected" : "Not Connected", false, "", this::settings);
      }
      if (list.getChildCount() == 0) message(a.isEnabled() ? "Niciun dispozitiv asociat" : "Bluetooth este oprit");
      else postDelayed(() -> { if (isAttachedToWindow()) devices(); }, 3000);
    } catch (SecurityException e) { message("Permisiune Bluetooth refuzată"); }
  }
}

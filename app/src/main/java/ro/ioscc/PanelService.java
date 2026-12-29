package ro.ioscc;
import android.accessibilityservice.AccessibilityService;
import android.app.Notification;
import android.content.*;
import android.graphics.PixelFormat;
import android.graphics.drawable.GradientDrawable;
import android.hardware.camera2.*;
import android.media.AudioManager;
import android.os.*;
import android.provider.Settings;
import android.service.notification.StatusBarNotification;
import android.view.*;
import android.view.accessibility.AccessibilityEvent;
import android.widget.*;
import androidx.dynamicanimation.animation.*;
import java.util.*;

public class PanelService extends AccessibilityService {
  static PanelService me;
  WindowManager wm; FrameLayout panel; LinearLayout box; boolean notif, torch; String open;
  final Handler h = new Handler(Looper.getMainLooper());
  final List<View> edges = new ArrayList<>();

  static void changed() { if (me != null) me.h.post(() -> { if (me.panel != null && me.notif) me.fill(); }); }

  @Override protected void onServiceConnected() {
    me = this; wm = getSystemService(WindowManager.class);
    edge(Gravity.LEFT, true); edge(Gravity.RIGHT, false);
    getSystemService(CameraManager.class).registerTorchCallback(new CameraManager.TorchCallback() {
      @Override public void onTorchModeChanged(String id, boolean on) { if (id.equals("0")) torch = on; }
    }, h);
    h.postDelayed(() -> Sh.systemPanel(true), 1500);
  }
  @Override public void onAccessibilityEvent(AccessibilityEvent e) {}
  @Override public void onInterrupt() {}
  @Override public boolean onUnbind(Intent i) {
    Sh.systemPanel(false); close();
    for (View v : edges) wm.removeView(v);
    edges.clear(); me = null; return false;
  }

  int dp(float v) { return (int) (v * getResources().getDisplayMetrics().density); }

  WindowManager.LayoutParams params(int w, int ht) {
    WindowManager.LayoutParams p = new WindowManager.LayoutParams(w, ht,
      WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
      WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE | WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN | WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
      PixelFormat.TRANSLUCENT);
    p.layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS;
    return p;
  }

  void edge(int side, boolean isNotif) {
    View v = new View(this);
    WindowManager.LayoutParams p = params(getResources().getDisplayMetrics().widthPixels / 2, dp(36));
    p.gravity = Gravity.TOP | side;
    final float[] y = new float[1];
    v.setOnTouchListener((x, e) -> {
      if (e.getAction() == MotionEvent.ACTION_DOWN) y[0] = e.getRawY();
      else if (e.getRawY() - y[0] > dp(30) && panel == null) show(isNotif);
      return true;
    });
    wm.addView(v, p); edges.add(v);
  }

  void show(boolean isNotif) {
    notif = isNotif; open = null;
    final float[] y = new float[1];
    panel = new FrameLayout(this) {
      @Override public boolean onTouchEvent(MotionEvent e) {
        if (e.getAction() == 0) y[0] = e.getRawY();
        if (e.getAction() == 1 && y[0] - e.getRawY() > -dp(10)) close();
        return true;
      }
    };
    panel.setBackgroundColor(0x55000000);
    ScrollView s = new ScrollView(this);
    box = new LinearLayout(this); box.setOrientation(1); box.setPadding(dp(20), dp(8), dp(20), dp(40));
    s.addView(box);
    FrameLayout.LayoutParams sp = new FrameLayout.LayoutParams(-1, -2); sp.topMargin = dp(48);
    panel.addView(s, sp);
    WindowManager.LayoutParams p = params(-1, -1);
    p.flags |= WindowManager.LayoutParams.FLAG_BLUR_BEHIND; p.setBlurBehindRadius(dp(30));
    wm.addView(panel, p);
    fill();
    box.setTranslationY(-dp(200));
    spring(box, DynamicAnimation.TRANSLATION_Y, 0);
  }
  void close() { if (panel != null) { wm.removeView(panel); panel = null; } }

  void spring(View v, DynamicAnimation.ViewProperty prop, float to) {
    SpringAnimation a = new SpringAnimation(v, prop, to);
    a.getSpring().setStiffness(400).setDampingRatio(0.45f);
    a.start();
  }

  TextView card(String text, boolean on, Runnable r) {
    TextView t = new TextView(this);
    t.setText(text); t.setTextSize(15); t.setPadding(dp(16), dp(14), dp(16), dp(14));
    t.setGravity(Gravity.CENTER_VERTICAL);
    style(t, on);
    t.setOnTouchListener((v, e) -> {
      int a = e.getAction();
      if (a == MotionEvent.ACTION_DOWN) { spring(v, DynamicAnimation.SCALE_X, 1.08f); spring(v, DynamicAnimation.SCALE_Y, 1.04f); }
      if (a == MotionEvent.ACTION_UP || a == MotionEvent.ACTION_CANCEL) { spring(v, DynamicAnimation.SCALE_X, 1); spring(v, DynamicAnimation.SCALE_Y, 1); }
      return false;
    });
    t.setOnClickListener(v -> r.run());
    return t;
  }
  void style(TextView t, boolean on) {
    GradientDrawable g = new GradientDrawable();
    g.setCornerRadius(dp(32)); g.setColor(on ? 0xF2FFFFFF : 0x40FFFFFF); g.setStroke(1, 0x66FFFFFF);
    t.setBackground(g); t.setTextColor(on ? 0xFF007AFF : 0xFFFFFFFF);
  }
  void add(View v) { LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(-1, -2); p.bottomMargin = dp(10); box.addView(v, p); }
  LinearLayout row;
  void tile(View v) {
    if (row == null || row.getChildCount() == 2) { row = new LinearLayout(this); add(row); }
    LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(0, dp(72), 1); p.setMargins(dp(5), 0, dp(5), 0);
    row.addView(v, p);
  }

  void toggle(String name, boolean on, String cmdOn, String cmdOff) {
    final boolean[] s = {on};
    TextView[] t = new TextView[1];
    t[0] = card(name, on, () -> {
      if (!Sh.run(s[0] ? cmdOff : cmdOn)) { Toast.makeText(this, "Shizuku nu este activ", 0).show(); return; }
      s[0] = !s[0]; style(t[0], s[0]);
    });
    tile(t[0]);
  }
  int global(String k) { return Settings.Global.getInt(getContentResolver(), k, 0); }

  void slider(String name, int max, int value, java.util.function.IntConsumer f) {
    TextView t = new TextView(this); t.setText(name); t.setTextColor(-1); add(t);
    SeekBar b = new SeekBar(this); b.setMax(max); b.setProgress(value); b.setMinHeight(dp(40));
    b.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
      public void onProgressChanged(SeekBar s, int p, boolean user) { if (user) f.accept(p); }
      public void onStartTrackingTouch(SeekBar s) { spring(s, DynamicAnimation.SCALE_Y, 1.5f); }
      public void onStopTrackingTouch(SeekBar s) { spring(s, DynamicAnimation.SCALE_Y, 1); }
    });
    add(b);
  }

  void fill() { box.removeAllViews(); row = null; if (notif) notifications(); else controls(); }

  void controls() {
    AudioManager am = getSystemService(AudioManager.class);
    boolean plane = global("airplane_mode_on") == 1;
    int ring = am.getRingerMode();
    int bat = getSystemService(BatteryManager.class).getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY);
    TextView st = new TextView(this); st.setTextColor(-1); st.setTextSize(16);
    st.setText((plane ? "✈  " : "") + (ring == 0 ? "Silențios" : ring == 1 ? "Vibrații" : "Sunet") + "          " + bat + "% 🔋");
    add(st);
    toggle("Wi-Fi", global("wifi_on") != 0, "svc wifi enable", "svc wifi disable");
    toggle("Bluetooth", global("bluetooth_on") != 0, "svc bluetooth enable", "svc bluetooth disable");
    toggle("✈  Mod avion", plane, "cmd connectivity airplane-mode enable", "cmd connectivity airplane-mode disable");
    toggle("Date mobile", global("mobile_data") == 1, "svc data enable", "svc data disable");
    toggle("☾  Nu deranja", global("zen_mode") != 0, "cmd notification set_dnd on", "cmd notification set_dnd off");
    toggle("Rotire automată", Settings.System.getInt(getContentResolver(), "accelerometer_rotation", 0) == 1,
      "settings put system accelerometer_rotation 1", "settings put system accelerometer_rotation 0");
    TextView[] fl = new TextView[1];
    fl[0] = card("Lanternă", torch, () -> {
      try { torch = !torch; getSystemService(CameraManager.class).setTorchMode("0", torch); style(fl[0], torch); }
      catch (CameraAccessException e) { torch = false; }
    });
    tile(fl[0]);
    tile(card("Oprire", false, () -> { close(); performGlobalAction(GLOBAL_ACTION_POWER_DIALOG); }));
    slider("☀  Luminozitate", 255, Settings.System.getInt(getContentResolver(), "screen_brightness", 128),
      p -> Sh.run("settings put system screen_brightness " + Math.max(1, p)));
    slider("🔊  Volum", am.getStreamMaxVolume(3), am.getStreamVolume(3), p -> am.setStreamVolume(3, p, 0));
  }

  void notifications() {
    TextView clock = new TextClock(this);
    ((TextClock) clock).setFormat24Hour("EEE d MMM\nHH:mm"); ((TextClock) clock).setFormat12Hour("EEE d MMM\nh:mm");
    clock.setTextSize(44); clock.setTextColor(-1); clock.setGravity(Gravity.CENTER); add(clock);
    Map<String, List<StatusBarNotification>> groups = new LinkedHashMap<>();
    if (NotifService.me != null) {
      StatusBarNotification[] all = NotifService.me.getActiveNotifications();
      Arrays.sort(all, (a, b) -> Long.compare(b.getPostTime(), a.getPostTime()));
      for (StatusBarNotification n : all)
        if ((n.getNotification().flags & Notification.FLAG_GROUP_SUMMARY) == 0)
          groups.computeIfAbsent(n.getPackageName(), k -> new ArrayList<>()).add(n);
    }
    if (!groups.containsKey(open)) open = null;
    add(card("Notification Center                    ✕", false, () -> {
      if (NotifService.me == null) return;
      for (Map.Entry<String, List<StatusBarNotification>> g : groups.entrySet())
        if (open == null || open.equals(g.getKey()))
          for (StatusBarNotification n : g.getValue()) if (n.isClearable()) NotifService.me.cancelNotification(n.getKey());
      open = null;
    }));
    for (Map.Entry<String, List<StatusBarNotification>> g : groups.entrySet()) {
      List<StatusBarNotification> l = g.getValue();
      boolean expanded = g.getKey().equals(open);
      for (StatusBarNotification n : expanded || l.size() == 1 ? l : l.subList(0, 1)) {
        Bundle x = n.getNotification().extras;
        String text = x.getCharSequence(Notification.EXTRA_TITLE, "") + "\n" + x.getCharSequence(Notification.EXTRA_TEXT, "");
        if (!expanded && l.size() > 1) text += "\n+" + (l.size() - 1) + " notificări";
        TextView c = card(text, false, () -> {
          if (l.size() > 1 && !g.getKey().equals(open)) { open = g.getKey(); fill(); return; }
          try { if (n.getNotification().contentIntent != null) n.getNotification().contentIntent.send(); close(); }
          catch (Exception e) {}
        });
        try {
          android.graphics.drawable.Drawable ic = getPackageManager().getApplicationIcon(n.getPackageName());
          ic.setBounds(0, 0, dp(38), dp(38));
          c.setCompoundDrawables(ic, null, null, null); c.setCompoundDrawablePadding(dp(12));
        } catch (Exception e) {}
        add(c);
      }
    }
  }
}

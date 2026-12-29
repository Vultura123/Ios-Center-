package ro.ioscc;
import android.accessibilityservice.AccessibilityService;
import android.app.Notification;
import android.content.*;
import android.graphics.*;
import android.provider.MediaStore;
import android.text.TextUtils;
import android.text.format.DateUtils;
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
    h.postDelayed(() -> Sh.systemPanel(getSharedPreferences("s", 0).getBoolean("off", true)), 1500);
  }
  @Override public void onAccessibilityEvent(AccessibilityEvent e) {}
  @Override public void onInterrupt() {}
  @Override public boolean onUnbind(Intent i) {
    Sh.systemPanel(false); closeNow();
    for (View v : edges) wm.removeView(v);
    edges.clear(); me = null; return false;
  }

  int dp(float v) { return (int) (v * getResources().getDisplayMetrics().density); }

  WindowManager.LayoutParams params(int w, int ht) {
    WindowManager.LayoutParams p = new WindowManager.LayoutParams(w, ht,
      WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
      WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE | WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED | WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN | WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
      PixelFormat.TRANSLUCENT);
    p.layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS;
    return p;
  }

  void edge(int side, boolean isNotif) {
    View v = new View(this);
    WindowManager.LayoutParams p = params(getResources().getDisplayMetrics().widthPixels * 3 / 10, dp(36));
    p.gravity = Gravity.TOP | side;
    final float[] y = new float[1];
    final boolean[] mine = new boolean[1];
    v.setOnTouchListener((x, e) -> {
      int a = e.getActionMasked();
      float dy = e.getRawY() - y[0], h0 = getResources().getDisplayMetrics().heightPixels;
      android.content.SharedPreferences pr = getSharedPreferences("s", 0);
      if (!pr.getBoolean("lock", true) && getSystemService(android.app.KeyguardManager.class).isKeyguardLocked()) return true;
      if (a == 0) { y[0] = e.getRawY(); mine[0] = false; }
      else if (a == 2) {
        if (!mine[0] && dy > dp(12) && panel == null && !busy) { mine[0] = dragging = true; want = 0; end = 1; show(!pr.getBoolean("cc", true) || (pr.getBoolean("nc", true) && isNotif)); }
        if (mine[0]) { want = Math.max(0, Math.min(1, dy / (h0 * .4f))); progress(want); }
      } else if (mine[0]) settle(want > .3f ? 1 : 0);
      return true;
    });
    wm.addView(v, p); edges.add(v);
  }

  boolean busy, dragging;
  float prog, want, end;
  View bgView, dimView, content;
  android.animation.ValueAnimator anim;

  void progress(float p) {
    if (panel == null || content == null) return;
    prog = p;
    if (bgView != null) {
      bgView.setAlpha(Math.min(1, p * 2));
      float r = Math.max(1, 90 * p);
      ((View) bgView).setRenderEffect(RenderEffect.createBlurEffect(r, r, Shader.TileMode.CLAMP));
    } else {
      WindowManager.LayoutParams lp = (WindowManager.LayoutParams) panel.getLayoutParams();
      lp.setBlurBehindRadius((int) (dp(45) * p)); wm.updateViewLayout(panel, lp);
    }
    dimView.setAlpha(p);
    content.setAlpha(Math.min(1, p * 1.3f));
    content.setTranslationY(-(1 - p) * dp(220));
    content.setScaleX(.92f + .08f * p); content.setScaleY(.92f + .08f * p);
  }
  void settle(float to) {
    dragging = false; end = to;
    if (panel == null) return;
    if (anim != null) anim.cancel();
    View mine = panel;
    anim = android.animation.ValueAnimator.ofFloat(prog, to);
    anim.setDuration(to == 1 ? 260 : 200);
    anim.setInterpolator(new android.view.animation.DecelerateInterpolator(1.6f));
    anim.addUpdateListener(a -> progress((float) a.getAnimatedValue()));
    anim.addListener(new android.animation.AnimatorListenerAdapter() {
      boolean cancelled;
      @Override public void onAnimationCancel(android.animation.Animator a) { cancelled = true; }
      @Override public void onAnimationEnd(android.animation.Animator a) { if (!cancelled && to == 0 && panel == mine) closeNow(); }
    });
    anim.start();
  }
  void bounce() {
    ViewGroup g = content instanceof Pages ? (ViewGroup) content : box;
    for (int i = 0; i < g.getChildCount(); i++) {
      View c = g.getChildAt(i);
      c.setScaleX(.8f); c.setScaleY(.8f);
      h.postDelayed(() -> { spring(c, DynamicAnimation.SCALE_X, 1); spring(c, DynamicAnimation.SCALE_Y, 1); }, 40 + i * 9L);
    }
  }
  void show(boolean isNotif) {
    if (busy) return;
    busy = true;
    if (wm.isCrossWindowBlurEnabled()) { open(isNotif, null); return; }
    takeScreenshot(Display.DEFAULT_DISPLAY, getMainExecutor(), new TakeScreenshotCallback() {
      @Override public void onSuccess(ScreenshotResult r) {
        Bitmap bm = Bitmap.wrapHardwareBuffer(r.getHardwareBuffer(), r.getColorSpace());
        r.getHardwareBuffer().close();
        open(isNotif, bm);
      }
      @Override public void onFailure(int code) { open(isNotif, null); }
    });
  }

  void open(boolean isNotif, Bitmap shot) {
    busy = false; notif = isNotif; open = null; bgView = null; prog = 0;
    panel = new FrameLayout(this);
    if (shot != null) {
      ImageView bg = new ImageView(this);
      bg.setImageBitmap(shot); bg.setScaleType(ImageView.ScaleType.FIT_XY);
      bg.setRenderEffect(RenderEffect.createBlurEffect(90, 90, Shader.TileMode.CLAMP));
      panel.addView(bg, new FrameLayout.LayoutParams(-1, -1));
      bgView = bg;
    }
    View dim = new View(this); dim.setBackgroundColor(0x66000000); dimView = dim;
    panel.addView(dim, new FrameLayout.LayoutParams(-1, -1));
    if (!notif) {
      content = new Pages(this);
      panel.addView(content, new FrameLayout.LayoutParams(-1, -1));
      WindowManager.LayoutParams wp = params(-1, -1);
      if (shot == null) { wp.flags |= WindowManager.LayoutParams.FLAG_BLUR_BEHIND; wp.setBlurBehindRadius(dp(45)); }
      wm.addView(panel, wp);
      start();
      return;
    }
    ScrollView s = new ScrollView(this) {
      float y; boolean atEnd;
      @Override public boolean dispatchTouchEvent(MotionEvent e) {
        if (e.getAction() == 0) { y = e.getRawY(); atEnd = !canScrollVertically(1); }
        if (atEnd && e.getAction() == 2 && y - e.getRawY() > dp(20)) progress(Math.max(0, 1 - (y - e.getRawY()) / dp(500)));
        if (atEnd && (e.getAction() == 1 || e.getAction() == 3) && prog < 1) settle(prog < .8f ? 0 : 1);
        return super.dispatchTouchEvent(e);
      }
    };
    s.setFillViewport(true);
    box = new LinearLayout(this); box.setOrientation(1); box.setPadding(dp(14), dp(8), dp(14), dp(20));
    s.addView(box);
    FrameLayout.LayoutParams sp = new FrameLayout.LayoutParams(-1, -1);
    sp.topMargin = dp(48); sp.bottomMargin = 0;
    panel.addView(s, sp);
    content = s;
    WindowManager.LayoutParams p = params(-1, -1);
    if (shot == null) { p.flags |= WindowManager.LayoutParams.FLAG_BLUR_BEHIND; p.setBlurBehindRadius(dp(30)); }
    wm.addView(panel, p);
    fill();
    start();
  }
  void start() {
    progress(dragging ? want : 0);
    bounce();
    if (!dragging) settle(end);
  }

  GradientDrawable glass(int color, float radius) {
    GradientDrawable g = new GradientDrawable();
    g.setColor(color); g.setCornerRadius(dp(radius)); g.setStroke(dp(1), 0x55FFFFFF);
    return g;
  }
  void jelly(View v) {
    final float[] at = new float[2];
    v.setOnTouchListener((x, e) -> {
      int a = e.getActionMasked();
      if (a == 0) { at[0] = e.getRawX(); at[1] = e.getRawY(); spring(x, DynamicAnimation.SCALE_X, 1.09f); spring(x, DynamicAnimation.SCALE_Y, 1.09f); }
      else if (a == 2) {
        float dx = Math.max(-1, Math.min(1, (e.getRawX() - at[0]) / dp(120))), dy = Math.max(-1, Math.min(1, (e.getRawY() - at[1]) / dp(120)));
        x.setTranslationX(dx * dp(10)); x.setTranslationY(dy * dp(10));
        x.setScaleX(1.09f + Math.abs(dx) * .08f - Math.abs(dy) * .04f); x.setScaleY(1.09f + Math.abs(dy) * .08f - Math.abs(dx) * .04f);
      } else {
        spring(x, DynamicAnimation.SCALE_X, 1); spring(x, DynamicAnimation.SCALE_Y, 1);
        spring(x, DynamicAnimation.TRANSLATION_X, 0); spring(x, DynamicAnimation.TRANSLATION_Y, 0);
      }
      return false;
    });
  }
  TextView label(String text, float size, int color, boolean bold) {
    TextView t = new TextView(this);
    t.setText(text); t.setTextSize(size); t.setTextColor(color);
    if (bold) t.setTypeface(Typeface.create("sans-serif-medium", Typeface.BOLD));
    return t;
  }
  TextView circle(String text, int size, Runnable r) {
    TextView t = label(text, size / 2.6f, -1, false);
    t.setGravity(Gravity.CENTER); t.setBackground(glass(0x55303040, size / 2f));
    jelly(t); t.setOnClickListener(v -> r.run());
    return t;
  }
  void round(String text, int side, Runnable r) {
    FrameLayout.LayoutParams p = new FrameLayout.LayoutParams(dp(56), dp(56), Gravity.BOTTOM | side);
    p.setMargins(dp(44), 0, dp(44), dp(40));
    panel.addView(circle(text, 56, r), p);
  }

  void close() { settle(0); }
  void closeNow() { if (panel != null) { wm.removeView(panel); panel = null; content = null; } }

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

  void clock(String format, float size, int color) {
    TextClock c = new TextClock(this);
    c.setFormat12Hour(format); c.setFormat24Hour(format.replace('h', 'H'));
    c.setTextSize(size); c.setTextColor(color); c.setGravity(Gravity.CENTER); c.setIncludeFontPadding(false);
    c.setTypeface(Typeface.create("sans-serif-medium", Typeface.BOLD));
    add(c);
  }

  void notifications() {
    clock("EEE MMM d", 19, 0xE6FFFFFF);
    clock("h:mm", 104, 0xCCFFFFFF);
    Map<String, List<StatusBarNotification>> groups = new LinkedHashMap<>();
    if (NotifService.me != null) {
      StatusBarNotification[] all = NotifService.me.getActiveNotifications();
      Arrays.sort(all, (a, b) -> Long.compare(b.getPostTime(), a.getPostTime()));
      for (StatusBarNotification n : all)
        if ((n.getNotification().flags & Notification.FLAG_GROUP_SUMMARY) == 0)
          groups.computeIfAbsent(n.getPackageName(), k -> new ArrayList<>()).add(n);
    }
    if (!groups.containsKey(open)) open = null;
    LinearLayout head = new LinearLayout(this); head.setGravity(Gravity.CENTER_VERTICAL);
    head.addView(label("Notification Center", 22, -1, false), new LinearLayout.LayoutParams(0, -2, 1));
    head.addView(circle("\u2715", 34, () -> {
      if (NotifService.me == null) return;
      for (Map.Entry<String, List<StatusBarNotification>> g : groups.entrySet())
        if (open == null || open.equals(g.getKey()))
          for (StatusBarNotification n : g.getValue()) if (n.isClearable()) NotifService.me.cancelNotification(n.getKey());
      open = null;
    }), new LinearLayout.LayoutParams(dp(34), dp(34)));
    add(head);
    for (Map.Entry<String, List<StatusBarNotification>> g : groups.entrySet()) {
      List<StatusBarNotification> l = g.getValue();
      boolean stacked = l.size() > 1 && !g.getKey().equals(open);
      for (StatusBarNotification n : stacked ? l.subList(0, 1) : l) item(g.getKey(), n, stacked, l.size());
    }
  }

  void item(String pkg, StatusBarNotification n, boolean stacked, int count) {
    Bundle x = n.getNotification().extras;
    LinearLayout c = new LinearLayout(this);
    c.setGravity(Gravity.CENTER_VERTICAL); c.setPadding(dp(12), dp(12), dp(14), dp(12));
    c.setBackground(glass(0x66505068, 24));
    FrameLayout icon = new FrameLayout(this);
    ImageView im = new ImageView(this);
    try { im.setImageDrawable(getPackageManager().getApplicationIcon(pkg)); } catch (Exception e) {}
    icon.addView(im, new FrameLayout.LayoutParams(dp(38), dp(38), Gravity.BOTTOM | Gravity.LEFT));
    if (stacked) {
      TextView badge = label(String.valueOf(count), 11, 0xFF000000, true);
      badge.setGravity(Gravity.CENTER); badge.setBackground(glass(0xF2FFFFFF, 9));
      icon.addView(badge, new FrameLayout.LayoutParams(dp(18), dp(18), Gravity.TOP | Gravity.RIGHT));
    }
    c.addView(icon, new LinearLayout.LayoutParams(dp(46), dp(46)));
    LinearLayout texts = new LinearLayout(this); texts.setOrientation(1); texts.setPadding(dp(10), 0, 0, 0);
    LinearLayout top = new LinearLayout(this);
    TextView title = label(String.valueOf(x.getCharSequence(Notification.EXTRA_TITLE, "")), 15, -1, true);
    title.setMaxLines(1); title.setEllipsize(TextUtils.TruncateAt.END);
    top.addView(title, new LinearLayout.LayoutParams(0, -2, 1));
    top.addView(label(DateUtils.getRelativeTimeSpanString(n.getPostTime(), System.currentTimeMillis(), 60000, DateUtils.FORMAT_ABBREV_RELATIVE).toString(), 12, 0x99FFFFFF, false));
    texts.addView(top);
    TextView body = label(String.valueOf(x.getCharSequence(Notification.EXTRA_TEXT, "")), 15, 0xF2FFFFFF, false);
    body.setMaxLines(2); body.setEllipsize(TextUtils.TruncateAt.END);
    texts.addView(body);
    c.addView(texts, new LinearLayout.LayoutParams(0, -2, 1));
    jelly(c);
    c.setOnClickListener(v -> {
      if (stacked) { open = pkg; fill(); return; }
      try { if (n.getNotification().contentIntent != null) n.getNotification().contentIntent.send(); close(); }
      catch (Exception e) {}
    });
    add(c);
    if (stacked) for (int i = 1; i <= Math.min(2, count - 1); i++) {
      View layer = new View(this); layer.setBackground(glass(0x44505068, 10));
      LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(-1, dp(9));
      p.setMargins(dp(14 * i), -dp(10), dp(14 * i), dp(10));
      box.addView(layer, p);
    }
  }
}

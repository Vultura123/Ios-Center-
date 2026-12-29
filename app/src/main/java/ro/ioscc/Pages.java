package ro.ioscc;
import android.content.*;
import android.graphics.*;
import android.graphics.drawable.GradientDrawable;
import android.hardware.camera2.CameraManager;
import android.media.*;
import android.media.session.MediaController;
import android.media.session.*;
import android.os.BatteryManager;
import android.provider.Settings;
import android.text.TextUtils;
import android.view.*;
import android.widget.*;
import androidx.dynamicanimation.animation.DynamicAnimation;
import java.util.List;

// Coordinates are taken from the 234px wide reference image.
class Pages extends FrameLayout {
  static boolean rec;
  final PanelService s; final float u; final AudioManager am;
  int page; float downY; String track;

  Pages(PanelService s) {
    super(s); this.s = s;
    u = getResources().getDisplayMetrics().widthPixels / 234f;
    am = s.getSystemService(AudioManager.class);
    draw();
  }

  <T extends View> T at(T v, float x, float y, float w, float h) {
    LayoutParams p = new LayoutParams((int) (w * u), (int) (h * u));
    p.leftMargin = (int) (x * u); p.topMargin = (int) (y * u);
    addView(v, p); return v;
  }
  GradientDrawable bg(int color, float r) {
    GradientDrawable g = new GradientDrawable();
    g.setColor(color); g.setCornerRadius(r * u); g.setStroke((int) Math.max(1, u * .4f), 0x44FFFFFF);
    return g;
  }
  ImageView icon(int res, float x, float y, float size, int color, Runnable r) {
    ImageView v = new ImageView(s); v.setImageResource(res); v.setColorFilter(color);
    at(v, x - size / 2, y - size / 2, size, size);
    if (r != null) { s.jelly(v); v.setOnClickListener(a -> r.run()); }
    return v;
  }
  TextView text(String t, float x, float y, float w, float size, int color) {
    TextView v = new TextView(s); v.setText(t); v.setTextSize(0, size * u); v.setTextColor(color);
    v.setSingleLine(); v.setEllipsize(TextUtils.TruncateAt.END);
    v.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
    at(v, x, y, w, size * 1.5f); return v;
  }
  void tile(float x, float y, int res, String title, String sub, boolean on, int tint, Runnable r) {
    FrameLayout f = new FrameLayout(s); f.setBackground(bg(on ? 0xF5FFFFFF : 0x3CFFFFFF, 21));
    at(f, x, y, 91, 42);
    View ring = new View(s); ring.setBackground(bg(on ? 0x14000000 : 0x26FFFFFF, 16));
    LayoutParams rp = new LayoutParams((int) (32 * u), (int) (32 * u), Gravity.CENTER_VERTICAL);
    rp.leftMargin = (int) (4 * u); f.addView(ring, rp);
    ImageView i = new ImageView(s); i.setImageResource(res); i.setColorFilter(on ? tint : -1);
    LayoutParams ip = new LayoutParams((int) (20 * u), (int) (20 * u), Gravity.CENTER_VERTICAL);
    ip.leftMargin = (int) (10 * u); f.addView(i, ip);
    TextView t = new TextView(s); t.setText(sub == null ? title : title + "\n" + sub);
    t.setTextSize(0, 8.2f * u); t.setTextColor(on ? 0xFF111111 : -1); t.setGravity(Gravity.CENTER_VERTICAL);
    t.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
    LayoutParams tp = new LayoutParams(-1, -1); tp.leftMargin = (int) (36 * u); f.addView(t, tp);
    s.jelly(f); f.setOnClickListener(v -> r.run());
  }
  void shell(String cmd) {
    if (!Sh.run(cmd)) Toast.makeText(s, "Shizuku nu este activ", 0).show();
    postDelayed(this::draw, 700);
  }
  void popup(boolean wifi) { s.panel.addView(new Popup(s, this, wifi), new LayoutParams(-1, -1)); }
  void toggle(float x, float y, Runnable r) {
    View v = at(new View(s), x, y, 32, 32); v.setOnClickListener(a -> r.run());
  }
  void launch(String pkg) {
    Intent i = s.getPackageManager().getLaunchIntentForPackage(pkg);
    if (i == null) { Toast.makeText(s, "Aplicația nu este instalată", 0).show(); return; }
    s.close(); s.startActivity(i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
  }
  boolean flag(String k) { return Settings.Global.getInt(s.getContentResolver(), k, 0) != 0; }
  String state(boolean b) { return b ? "On" : "Off"; }

  void draw() {
    removeAllViews();
    icon(R.drawable.i_heart, 221, 243, 11, page == 0 ? -1 : 0x66FFFFFF, () -> go(0));
    icon(R.drawable.i_note, 221, 273, 11, page == 1 ? -1 : 0x66FFFFFF, () -> go(1));
    if (page == 1) { music(); return; }
    boolean wifi = flag("wifi_on"), bt = flag("bluetooth_on"), plane = flag("airplane_mode_on"),
      data = flag("mobile_data"), dnd = flag("zen_mode"),
      lock = Settings.System.getInt(s.getContentResolver(), "accelerometer_rotation", 0) == 0;
    int blue = 0xFF1E88FF, orange = 0xFFFF9500;
    icon(R.drawable.i_plus, 22, 20, 14, -1, () -> launch(s.getPackageName()));
    icon(R.drawable.i_power, 208, 20, 12, -1, () -> { s.close(); s.performGlobalAction(PanelService.GLOBAL_ACTION_POWER_DIALOG); });
    int ring = am.getRingerMode();
    icon(plane ? R.drawable.i_plane : ring == 0 ? R.drawable.i_mute : ring == 1 ? R.drawable.i_vib : R.drawable.i_bell, 27, 64, 11, -1, null);

    tile(18, 86, R.drawable.i_wifi, "Wi-Fi", state(wifi), wifi, blue, () -> popup(true));
    toggle(22, 91, () -> shell("svc wifi " + (wifi ? "disable" : "enable")));
    tile(118, 86, R.drawable.i_bt, "Bluetooth", state(bt), bt, blue, () -> popup(false));
    toggle(122, 91, () -> shell("svc bluetooth " + (bt ? "disable" : "enable")));
    tile(18, 137, R.drawable.i_plane, "Airplane\nMode", state(plane), plane, orange, () -> shell("cmd connectivity airplane-mode " + (plane ? "disable" : "enable")));
    tile(118, 137, R.drawable.i_cell, "Cellular Data", state(data), data, 0xFF34C759, () -> shell("svc data " + (data ? "disable" : "enable")));
    tile(18, 187, R.drawable.i_moon, "Focus  \u21D5", null, dnd, 0xFF5E5CE6, () -> shell("cmd notification set_dnd " + (dnd ? "off" : "on")));
    tile(118, 187, R.drawable.i_share, "AirDrop", "Quick Share", false, blue, () -> { s.close(); Sh.run("am start -a com.google.android.gms.RECEIVE_NEARBY"); });
    tile(18, 237, R.drawable.i_torch, "Flashlight", state(s.torch), s.torch, blue, () -> {
      try { s.torch = !s.torch; s.getSystemService(CameraManager.class).setTorchMode("0", s.torch); } catch (Exception e) { s.torch = false; }
      draw();
    });
    tile(118, 237, R.drawable.i_rot, "Orientation", lock ? "Locked" : "Unlocked", lock, 0xFFFF3B30, () -> shell("settings put system accelerometer_rotation " + (lock ? 1 : 0)));
    tile(18, 287, R.drawable.i_qr, "Scan Code", null, false, blue, () -> launch("com.google.ar.lens"));
    tile(118, 287, R.drawable.i_shazam, "Recognize\nMusic", null, false, blue, () -> launch("com.shazam.android"));
    tile(18, 336, R.drawable.i_rec, "Screen\nRecording", null, rec, 0xFFFF3B30, () -> {
      if (!Sh.ok()) { shell(""); return; }
      rec = !rec;
      if (rec) { s.close(); Sh.run("sleep 1; screenrecord /sdcard/Movies/rec_$(date +%s).mp4"); }
      else { Sh.run("pkill -INT screenrecord"); draw(); }
    });
    tile(18, 386, R.drawable.i_lens, "Visual\nIntelligence", null, false, blue, () -> launch("com.google.ar.lens"));

    at(new Bar(Settings.System.getInt(s.getContentResolver(), "screen_brightness", 128) / 255f, R.drawable.i_sun, 0xFFFFCC00,
      f -> Sh.run("settings put system screen_brightness " + Math.max(1, (int) (f * 255)))), 118, 337, 40, 91);
    at(new Bar(am.getStreamVolume(3) / (float) am.getStreamMaxVolume(3), R.drawable.i_vol, 0xFF32ADE6,
      f -> am.setStreamVolume(3, Math.round(f * am.getStreamMaxVolume(3)), 0)), 168, 337, 40, 91);
  }

  interface Change { void set(float f); }
  class Bar extends View {
    float v; final int res, tint; final Change c; final Paint p = new Paint(1); final Path clip = new Path();
    Bar(float v, int res, int tint, Change c) { super(s); this.v = v; this.res = res; this.tint = tint; this.c = c; }
    @Override protected void onDraw(Canvas cv) {
      clip.reset(); clip.addRoundRect(0, 0, getWidth(), getHeight(), 17 * u, 17 * u, Path.Direction.CW);
      cv.clipPath(clip);
      p.setColor(0x3CFFFFFF); cv.drawPaint(p);
      p.setColor(0xF5FFFFFF); cv.drawRect(0, getHeight() * (1 - v), getWidth(), getHeight(), p);
      android.graphics.drawable.Drawable d = s.getDrawable(res).mutate();
      int half = (int) (9 * u), x = getWidth() / 2, y = (int) (getHeight() - 18 * u);
      d.setTint(v > .25f ? tint : -1); d.setBounds(x - half, y - half, x + half, y + half); d.draw(cv);
    }
    @Override public boolean onTouchEvent(MotionEvent e) {
      getParent().requestDisallowInterceptTouchEvent(true);
      v = Math.max(0, Math.min(1, 1 - e.getY() / getHeight())); invalidate();
      boolean end = e.getAction() == 1 || e.getAction() == 3;
      if (e.getAction() == 0) s.spring(this, DynamicAnimation.SCALE_Y, 1.07f);
      if (end) { s.spring(this, DynamicAnimation.SCALE_Y, 1); c.set(v); }
      return true;
    }
  }

  MediaController player() {
    try {
      List<MediaController> l = s.getSystemService(MediaSessionManager.class).getActiveSessions(new ComponentName(s, NotifService.class));
      return l.isEmpty() ? null : l.get(0);
    } catch (SecurityException e) { return null; }
  }
  static String time(long ms) { return String.format("%d:%02d", ms / 60000, ms / 1000 % 60); }

  void music() {
    MediaController m = player();
    MediaMetadata d = m == null ? null : m.getMetadata();
    PlaybackState st = m == null ? null : m.getPlaybackState();
    boolean playing = st != null && st.getState() == PlaybackState.STATE_PLAYING;
    long len = d == null ? 0 : d.getLong(MediaMetadata.METADATA_KEY_DURATION);
    track = d == null ? null : d.getString(MediaMetadata.METADATA_KEY_TITLE);
    at(new View(s), 12, 80, 200, 358).setBackground(bg(0x30FFFFFF, 26));
    ImageView art = at(new ImageView(s), 26, 95, 172, 171);
    art.setBackground(bg(0x22FFFFFF, 8)); art.setClipToOutline(true); art.setScaleType(ImageView.ScaleType.CENTER_CROP);
    if (d != null) art.setImageBitmap(d.getBitmap(MediaMetadata.METADATA_KEY_ALBUM_ART));
    text(track == null ? "Not Playing" : track, 26, 272, 172, 10, -1);
    String who = d == null ? null : d.getString(MediaMetadata.METADATA_KEY_ARTIST);
    text(who == null ? "" : who, 26, 286, 172, 8, 0x99FFFFFF);
    SeekBar pos = at(new SeekBar(s), 18, 298, 188, 14);
    pos.setMax((int) Math.max(1, len)); pos.setThumbTintList(null); pos.getThumb().setAlpha(0);
    pos.setProgressTintList(android.content.res.ColorStateList.valueOf(-1));
    TextView now = text("-:--", 26, 312, 40, 7, 0x99FFFFFF);
    text(len > 0 ? time(len) : "-:--", 178, 312, 30, 7, 0x99FFFFFF);
    pos.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
      public void onProgressChanged(SeekBar b, int p, boolean user) {}
      public void onStartTrackingTouch(SeekBar b) { Pages.this.requestDisallowInterceptTouchEvent(true); }
      public void onStopTrackingTouch(SeekBar b) { if (m != null) m.getTransportControls().seekTo(b.getProgress()); }
    });
    icon(R.drawable.i_prev, 72, 338, 26, -1, () -> { if (m != null) m.getTransportControls().skipToPrevious(); });
    icon(playing ? R.drawable.i_pause : R.drawable.i_play, 112, 338, 34, -1, () -> {
      if (m == null) return;
      if (playing) m.getTransportControls().pause(); else m.getTransportControls().play();
      postDelayed(this::draw, 400);
    });
    icon(R.drawable.i_next, 152, 338, 26, -1, () -> { if (m != null) m.getTransportControls().skipToNext(); });
    at(new View(s), 26, 372, 172, 0);
    SeekBar vol = at(new SeekBar(s), 30, 364, 164, 16);
    vol.setMax(am.getStreamMaxVolume(3)); vol.setProgress(am.getStreamVolume(3));
    vol.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
      public void onProgressChanged(SeekBar b, int p, boolean user) { if (user) am.setStreamVolume(3, p, 0); }
      public void onStartTrackingTouch(SeekBar b) { Pages.this.requestDisallowInterceptTouchEvent(true); }
      public void onStopTrackingTouch(SeekBar b) {}
    });
    String name = "Nicio sursă";
    if (m != null) try { name = s.getPackageManager().getApplicationLabel(s.getPackageManager().getApplicationInfo(m.getPackageName(), 0)).toString(); } catch (Exception e) {}
    TextView src = text(name, 72, 396, 80, 8, -1);
    src.setGravity(Gravity.CENTER); src.setBackground(bg(0x33FFFFFF, 10)); s.jelly(src);
    src.setOnClickListener(v -> { if (m != null) launch(m.getPackageName()); });
    post(new Runnable() { public void run() {
      if (!pos.isAttachedToWindow()) return;
      MediaMetadata n = m == null ? null : m.getMetadata();
      String title = n == null ? null : n.getString(MediaMetadata.METADATA_KEY_TITLE);
      if (!TextUtils.equals(title, track)) { draw(); return; }
      PlaybackState p = m == null ? null : m.getPlaybackState();
      if (p != null && !pos.isPressed()) { pos.setProgress((int) p.getPosition()); now.setText(time(p.getPosition())); }
      pos.postDelayed(this, 1000);
    }});
  }

  void go(int to) {
    if (to == page) return;
    float from = to > page ? 120 * u : -120 * u;
    page = to; draw();
    setTranslationY(from); s.spring(this, DynamicAnimation.TRANSLATION_Y, 0);
  }
  @Override public boolean onInterceptTouchEvent(MotionEvent e) {
    if (e.getAction() == 0) downY = e.getRawY();
    return e.getAction() == 2 && Math.abs(e.getRawY() - downY) > 20 * u;
  }
  @Override public boolean onTouchEvent(MotionEvent e) {
    int a = e.getActionMasked();
    if (a == 0) { downY = e.getRawY(); return true; }
    float dy = e.getRawY() - downY, h = getResources().getDisplayMetrics().heightPixels;
    boolean fromBottom = downY > h * .82f;
    if (a == 2 && page == 0 && !fromBottom && dy < 0) s.progress(Math.max(0, 1 + dy / (h * .5f)));
    if (a == 1 || a == 3) {
      if (page == 1) { if (Math.abs(dy) > 30 * u) go(0); }
      else if (dy > 30 * u || (fromBottom && dy < -30 * u)) { s.settle(1); go(1); }
      else if (s.prog < .82f) s.close();
      else s.settle(1);
    }
    return true;
  }
}

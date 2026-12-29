package ro.ioscc;
import android.app.Activity;
import android.content.Intent;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.*;
import android.provider.Settings;
import android.view.*;
import android.widget.*;
import rikka.shizuku.Shizuku;

public class MainActivity extends Activity {
  LinearLayout l;
  @Override public void onWindowFocusChanged(boolean f) { super.onWindowFocusChanged(f); if (f) render(); }
  int dp(int v) { return (int) (v * getResources().getDisplayMetrics().density); }
  GradientDrawable bg(int c, int r) { GradientDrawable g = new GradientDrawable(); g.setColor(c); g.setCornerRadius(dp(r)); return g; }
  TextView text(String t, int size, int color, boolean bold) {
    TextView v = new TextView(this); v.setText(t); v.setTextSize(size); v.setTextColor(color);
    if (bold) v.setTypeface(Typeface.DEFAULT_BOLD);
    return v;
  }
  void card(View v) {
    LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(-1, -2); p.topMargin = dp(12); l.addView(v, p);
  }
  void step(String title, String why, boolean done, Runnable r) {
    LinearLayout c = new LinearLayout(this); c.setGravity(Gravity.CENTER_VERTICAL);
    c.setPadding(dp(18), dp(18), dp(18), dp(18)); c.setBackground(bg(0xFF2A2B33, 24));
    LinearLayout t = new LinearLayout(this); t.setOrientation(1);
    t.addView(text(title, 18, -1, true)); t.addView(text(why, 14, 0xFFAEB0BC, false));
    c.addView(t, new LinearLayout.LayoutParams(0, -2, 1));
    TextView s = text(done ? "✓" : "Activează", done ? 22 : 14, -1, true);
    s.setGravity(Gravity.CENTER); s.setBackground(bg(done ? 0xFF34C759 : 0xFF0A84FF, 20));
    c.addView(s, new LinearLayout.LayoutParams(done ? dp(40) : dp(96), dp(40)));
    c.setOnClickListener(v -> r.run());
    card(c);
  }
  void render() {
    ScrollView sv = new ScrollView(this);
    l = new LinearLayout(this); l.setOrientation(1); l.setPadding(dp(20), dp(56), dp(20), dp(40));
    sv.addView(l); sv.setBackgroundColor(0xFF121318);
    boolean acc = PanelService.me != null, not = NotifService.me != null, shz = Sh.ok(),
      bat = getSystemService(PowerManager.class).isIgnoringBatteryOptimizations(getPackageName());
    int left = (acc ? 0 : 1) + (not ? 0 : 1) + (shz ? 0 : 1) + (bat ? 0 : 1);
    ImageView i = new ImageView(this); i.setImageResource(R.drawable.ic_app);
    l.addView(i, new LinearLayout.LayoutParams(dp(72), dp(72)));
    l.addView(text("iOS Control Center", 28, -1, true));
    l.addView(text(left == 0 ? "Totul e gata" : "Pași rămași: " + left, 16, left == 0 ? 0xFF34C759 : 0xFFFF9F0A, false));
    step("Gesturi", "Ca să poți deschide panourile de sus", acc, () -> startActivity(new Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)));
    step("Notificări", "Ca să le vezi în panou", not, () -> startActivity(new Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS)));
    step("Shizuku", "Pentru Wi-Fi, Bluetooth și restul", shz, () -> {
      if (!Shizuku.pingBinder()) Toast.makeText(this, "Pornește întâi aplicația Shizuku", 1).show();
      else Shizuku.requestPermission(1);
    });
    step("Mereu activă", "Fără optimizarea bateriei", bat, () -> startActivity(new Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS, Uri.parse("package:" + getPackageName()))));
    Switch sw = new Switch(this); sw.setText("Ascunde panoul telefonului"); sw.setTextSize(16); sw.setTextColor(-1);
    sw.setPadding(dp(18), dp(18), dp(18), dp(18)); sw.setBackground(bg(0xFF2A2B33, 24));
    sw.setChecked(getSharedPreferences("s", 0).getBoolean("off", true));
    sw.setOnCheckedChangeListener((b, on) -> { getSharedPreferences("s", 0).edit().putBoolean("off", on).apply(); Sh.systemPanel(on); });
    card(sw);
    card(text("Blocat de Android? Setări → Aplicații → iOS Control Center → ⋮ → Permite setările restricționate.", 13, 0xFF8E909C, false));
    setContentView(sv);
  }
}

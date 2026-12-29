package ro.ioscc;
import android.app.Activity;
import android.content.*;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.*;
import android.provider.Settings;
import android.view.*;
import android.widget.*;
import rikka.shizuku.Shizuku;

public class MainActivity extends Activity {
  LinearLayout l, group; ScrollView sv; SharedPreferences p;
  @Override protected void onCreate(Bundle b) {
    super.onCreate(b);
    p = getSharedPreferences("s", 0);
    sv = new ScrollView(this); sv.setBackgroundColor(0xFF000000); setContentView(sv);
  }
  @Override public void onWindowFocusChanged(boolean f) { super.onWindowFocusChanged(f); if (f) render(); }
  int dp(int v) { return (int) (v * getResources().getDisplayMetrics().density); }
  GradientDrawable bg(int c, int r) { GradientDrawable g = new GradientDrawable(); g.setColor(c); g.setCornerRadius(dp(r)); return g; }
  TextView text(String t, int size, int color) {
    TextView v = new TextView(this); v.setText(t); v.setTextSize(size); v.setTextColor(color); return v;
  }
  void section(String name) {
    TextView h = text(name, 16, 0xFF8E8E93); h.setTypeface(Typeface.DEFAULT_BOLD);
    h.setPadding(dp(16), dp(28), 0, dp(8)); l.addView(h);
    group = new LinearLayout(this); group.setOrientation(1); group.setBackground(bg(0xFF1C1C1E, 16));
    l.addView(group);
  }
  LinearLayout row(int icon, int color, String title, String sub) {
    if (group.getChildCount() > 0) {
      View line = new View(this); line.setBackgroundColor(0xFF38383A);
      LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, 1); lp.leftMargin = dp(62); group.addView(line, lp);
    }
    LinearLayout r = new LinearLayout(this); r.setGravity(Gravity.CENTER_VERTICAL); r.setPadding(dp(16), dp(10), dp(12), dp(10));
    ImageView i = new ImageView(this); i.setImageResource(icon); i.setPadding(dp(6), dp(6), dp(6), dp(6)); i.setBackground(bg(color, 8));
    r.addView(i, new LinearLayout.LayoutParams(dp(32), dp(32)));
    LinearLayout t = new LinearLayout(this); t.setOrientation(1); t.setPadding(dp(14), 0, dp(8), 0);
    t.addView(text(title, 17, -1));
    if (sub != null) t.addView(text(sub, 14, 0xFF8E8E93));
    r.addView(t, new LinearLayout.LayoutParams(0, -2, 1));
    group.addView(r, new LinearLayout.LayoutParams(-1, -2));
    return r;
  }
  void link(int icon, int color, String title, boolean done, Runnable run) {
    LinearLayout r = row(icon, color, title, done ? "Activat" : "Apasă pentru activare");
    r.addView(text(done ? "✓" : "›", 24, done ? 0xFF30D158 : 0xFF636366));
    r.setOnClickListener(v -> run.run());
  }
  void toggle(int icon, int color, String title, String key, String other, Runnable after) {
    Switch s = new Switch(this); s.setChecked(p.getBoolean(key, true));
    s.setOnCheckedChangeListener((b, on) -> {
      // one page always stays enabled
      if (!on && other != null && !p.getBoolean(other, true)) { b.setChecked(true); return; }
      p.edit().putBoolean(key, on).apply();
      if (after != null) after.run();
    });
    row(icon, color, title, null).addView(s);
  }
  void render() {
    int scroll = sv.getScrollY();
    sv.removeAllViews();
    l = new LinearLayout(this); l.setOrientation(1); l.setPadding(dp(16), dp(52), dp(16), dp(48));
    TextView title = text("Setări", 20, -1); title.setTypeface(Typeface.DEFAULT_BOLD); title.setGravity(Gravity.CENTER);
    l.addView(title);

    section("Pagini folosite");
    toggle(R.drawable.i_wifi, 0xFF0A84FF, "Centru de control", "cc", "nc", null);
    toggle(R.drawable.i_bell, 0xFFFF453A, "Pagina de notificări", "nc", "cc", null);

    section("Deschidere");
    toggle(R.drawable.i_rot, 0xFFFF9F0A, "Și pe ecranul blocat", "lock", null, null);
    toggle(R.drawable.i_lens, 0xFF5E5CE6, "Ascunde panoul telefonului", "off", null, () -> Sh.systemPanel(p.getBoolean("off", true)));

    section("Permisiuni");
    link(R.drawable.i_plus, 0xFF30B0C7, "Gesturi (accesibilitate)", PanelService.me != null,
      () -> startActivity(new Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)));
    link(R.drawable.i_bell, 0xFFFF453A, "Acces la notificări", NotifService.me != null,
      () -> startActivity(new Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS)));
    link(R.drawable.i_share, 0xFFBF5AF2, "Shizuku", Sh.ok(), () -> {
      if (!Shizuku.pingBinder()) Toast.makeText(this, "Pornește întâi aplicația Shizuku", 1).show();
      else Shizuku.requestPermission(1);
    });
    link(R.drawable.i_batt, 0xFF30D158, "Mereu activă în fundal",
      getSystemService(PowerManager.class).isIgnoringBatteryOptimizations(getPackageName()),
      () -> startActivity(new Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS, Uri.parse("package:" + getPackageName()))));

    TextView help = text("Dacă Android blochează o permisiune: Setări → Aplicații → iOS Control Center → ⋮ → Permite setările restricționate.", 13, 0xFF8E8E93);
    help.setPadding(dp(16), dp(14), dp(16), 0); l.addView(help);
    sv.addView(l);
    sv.post(() -> sv.scrollTo(0, scroll));
  }
}

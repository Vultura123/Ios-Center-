package ro.ioscc;
import android.app.Activity;
import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.provider.Settings;
import android.widget.*;
import rikka.shizuku.Shizuku;
public class MainActivity extends Activity {
  LinearLayout l;
  @Override protected void onCreate(Bundle b) {
    super.onCreate(b);
    l = new LinearLayout(this); l.setOrientation(1); l.setPadding(48, 160, 48, 48);
    add("1. Activează accesibilitatea", () -> startActivity(new Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)));
    add("2. Acces la notificări", () -> startActivity(new Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS)));
    add("3. Permite Shizuku", () -> {
      if (!Shizuku.pingBinder()) Toast.makeText(this, "Pornește întâi Shizuku", 1).show();
      else Shizuku.requestPermission(1);
    });
    add("4. Fără optimizare baterie", () -> startActivity(new Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS, Uri.parse("package:" + getPackageName()))));
    add("Dezactivează panoul sistemului", () -> Sh.systemPanel(true));
    add("Restaurează panoul sistemului", () -> Sh.systemPanel(false));
    setContentView(l);
  }
  void add(String t, Runnable r) { Button x = new Button(this); x.setText(t); x.setOnClickListener(v -> r.run()); l.addView(x); }
}

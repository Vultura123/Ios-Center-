package ro.ioscc;
import android.content.pm.PackageManager;
import rikka.shizuku.Shizuku;
class Sh {
  static boolean ok() {
    try { return Shizuku.pingBinder() && Shizuku.checkSelfPermission() == PackageManager.PERMISSION_GRANTED; }
    catch (Exception e) { return false; }
  }
  static boolean run(String cmd) {
    if (!ok()) return false;
    try {
      java.lang.reflect.Method m = Shizuku.class.getDeclaredMethod("newProcess", String[].class, String[].class, String.class);
      m.setAccessible(true);
      m.invoke(null, new String[]{"sh", "-c", cmd}, null, null);
      return true;
    } catch (Exception e) { return false; }
  }
  static void systemPanel(boolean off) { run("cmd statusbar send-disable-flag " + (off ? "statusbar-expansion" : "none")); }
}

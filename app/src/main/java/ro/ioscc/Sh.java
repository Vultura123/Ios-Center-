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
  static String out(String cmd) {
    if (!ok()) return "";
    try {
      java.lang.reflect.Method m = Shizuku.class.getDeclaredMethod("newProcess", String[].class, String[].class, String.class);
      m.setAccessible(true);
      Process p = (Process) m.invoke(null, new String[]{"sh", "-c", cmd}, null, null);
      java.util.Scanner in = new java.util.Scanner(p.getInputStream(), "UTF-8").useDelimiter("\\A");
      String r = in.hasNext() ? in.next() : "";
      p.waitFor();
      return r;
    } catch (Exception e) { return ""; }
  }
  static void systemPanel(boolean off) { run("cmd statusbar send-disable-flag " + (off ? "statusbar-expansion" : "none")); }
}

import java.nio.file.*;
import com.gtnhdash.web.IsoIcon;
public class IsoTest {
  static byte[] read(String p) throws Exception { return p == null || p.isEmpty() || "-".equals(p) ? null : Files.readAllBytes(Paths.get(p)); }
  public static void main(String[] a) throws Exception {
    byte[] out = IsoIcon.render(read(a[0]), read(a[1]), read(a[2]), read(a[3]), 256);
    if (out == null) { System.out.println("NULL"); System.exit(2); }
    Files.write(Paths.get(a[4]), out);
    System.out.println("wrote " + out.length);
  }
}
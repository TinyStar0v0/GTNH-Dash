import com.gtnhdash.DashConfig;
import com.gtnhdash.data.DashboardState;
import com.gtnhdash.web.WebServer;

public class AuthHarness {
    public static void main(String[] args) throws Exception {
        DashConfig cfg = DashConfig.defaults();
        cfg.enabled = true;
        cfg.bindAddress = "127.0.0.1";
        cfg.port = Integer.parseInt(args[0]);
        cfg.token = "testtoken123";
        cfg.password = "test123";
        cfg.allowLoopback = false;
        cfg.allowIps = args.length > 1 ? args[1] : "";
        WebServer web = new WebServer(cfg, new DashboardState(cfg));
        web.start();
        System.out.println("READY " + cfg.port + " allowIps=[" + cfg.allowIps + "]");
        Thread.sleep(180000L);
    }
}
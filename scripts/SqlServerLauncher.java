import java.io.Console;
import java.nio.file.*;
import java.net.URLClassLoader;
import java.sql.*;
import java.util.*;
import java.util.jar.JarFile;

/** Local console bootstrap. Secrets remain in memory and are never passed on the command line. */
public class SqlServerLauncher {
  public static void main(String[] args) {
    try {
      run(args);
    } catch (Exception error) {
      System.err.println("\nUEHvivu could not start: " + error.getClass().getSimpleName());
      if (error instanceof SQLException sql) {
        System.err.println("SQL error code: " + sql.getErrorCode() + "; SQL state: " + sql.getSQLState());
        System.err.println("Check server THANH, TCP 1433, sa login/password and permissions to create UEHvivu.");
      } else if (error instanceof IllegalStateException) {
        System.err.println(error.getMessage());
      }
      System.exit(1);
    }
  }

  static void run(String[] args) throws Exception {
    boolean trustLocal = Arrays.asList(args).contains("--trust-local-certificate");
    int port = 8080;
    for (int i = 0; i < args.length; i++) {
      if (args[i].equals("--port")) {
        if (++i >= args.length) throw new IllegalStateException("Use --port followed by a port number, for example --port 8082.");
        try { port = Integer.parseInt(args[i]); }
        catch (NumberFormatException error) { throw new IllegalStateException("Port must be a number between 1024 and 65535."); }
        if (port < 1024 || port > 65535) throw new IllegalStateException("Port must be between 1024 and 65535.");
      }
    }
    // Fail before prompting for passwords when the requested local port is already occupied.
    try (java.net.ServerSocket probe = new java.net.ServerSocket()) {
      probe.setReuseAddress(false);
      probe.bind(new java.net.InetSocketAddress("127.0.0.1", port));
    } catch (java.io.IOException error) {
      throw new IllegalStateException("Port " + port + " is not available. Run again with --port 8082 or another free port.");
    }
    Path root = Path.of("").toAbsolutePath();
    Path app = root.resolve("target/uehvivu-1.0.0.jar");
    if (!Files.isRegularFile(app)) throw new IllegalStateException("Missing target/uehvivu-1.0.0.jar. Build the project first.");
    Console console = System.console();
    if (console == null) throw new IllegalStateException("Open CMD and run run-sqlserver.cmd interactively. Password entry needs a console.");
    System.out.println("UEHvivu | SQL Server THANH:1433 | Database UEHvivu | Login sa");
    System.out.println("This creates UEHvivu only if missing. Existing databases are not deleted.");
    System.out.println(trustLocal ? "Local self-signed certificate accepted for this connection only; encryption remains enabled." : "TLS certificate validation enabled.");
    char[] secret = console.readPassword("SQL Server sa password (hidden): ");
    if (secret == null || secret.length == 0) throw new IllegalStateException("Password was not entered.");
    Path driverPath = root.resolve(".tools/sqlserver-jdbc.jar");
    Files.createDirectories(driverPath.getParent());
    try (JarFile jar = new JarFile(app.toFile())) {
      var entry = jar.stream().filter(e -> e.getName().startsWith("BOOT-INF/lib/mssql-jdbc-") && e.getName().endsWith(".jar")).findFirst().orElseThrow(() -> new IllegalStateException("JDBC driver not found inside application JAR."));
      try (var input = jar.getInputStream(entry)) {
        Files.copy(input, driverPath, StandardCopyOption.REPLACE_EXISTING);
      }
    }
    Properties properties = new Properties();
    properties.setProperty("user", "sa");
    properties.setProperty("password", new String(secret));
    Arrays.fill(secret, '\0');
    String base = "jdbc:sqlserver://THANH:1433;encrypt=true;trustServerCertificate=" + trustLocal + ";loginTimeout=10;";
    try (URLClassLoader loader = new URLClassLoader(new java.net.URL[]{driverPath.toUri().toURL()}, ClassLoader.getPlatformClassLoader())) {
      Driver driver = (Driver) Class.forName("com.microsoft.sqlserver.jdbc.SQLServerDriver", true, loader).getDeclaredConstructor().newInstance();
      try (Connection connection = driver.connect(base + "databaseName=master", properties); Statement statement = connection.createStatement()) {
        statement.executeUpdate("IF DB_ID(N'UEHvivu') IS NULL CREATE DATABASE [UEHvivu]");
      }
      boolean needsAdmin;
      try (Connection connection = driver.connect(base + "databaseName=UEHvivu", properties); Statement statement = connection.createStatement()) {
        try (ResultSet result = statement.executeQuery("SELECT CASE WHEN OBJECT_ID(N'dbo.accounts', N'U') IS NULL THEN 1 ELSE 0 END")) {
          result.next(); needsAdmin = result.getInt(1) == 1;
        }
        if (!needsAdmin) try (ResultSet result = statement.executeQuery("SELECT COUNT(*) FROM dbo.accounts WHERE email = N'admin@uehvivu.vn'")) {
          result.next(); needsAdmin = result.getInt(1) == 0;
        }
      }
      System.out.println("Connected successfully. Database UEHvivu is ready on THANH.");
      ProcessBuilder process = new ProcessBuilder(Path.of(System.getProperty("java.home"), "bin", "java.exe").toString(), "-jar", app.toString(), "--spring.profiles.active=sqlserver", "--server.address=127.0.0.1", "--server.port=" + port);
      process.directory(root.toFile()); process.inheritIO();
      var env = process.environment();
      env.put("DB_URL", base + "databaseName=UEHvivu");
      env.put("DB_USER", "sa"); env.put("DB_PASSWORD", properties.getProperty("password"));
      env.put("APP_SEED", "true"); env.put("DEMO_PAYMENTS", "true");
      if (needsAdmin) {
        System.out.println("Tao mat khau WEBSITE cho admin@uehvivu.vn (khong phai mat khau sa).");
        System.out.println("Tu 12 ky tu; khong bat buoc dau !. Khi go se KHONG hien chu hoac dau *. Go xong nhan Enter.");
        while (true) {
          char[] admin = console.readPassword("Nhap mat khau admin moi: ");
          char[] confirm = null;
          try {
            if (admin == null) throw new IllegalStateException("Da huy nhap mat khau.");
            if (admin.length < 12) {
              System.out.println("Mat khau qua ngan: can it nhat 12 ky tu. Hay nhap lai.");
              continue;
            }
            if (new String(admin).getBytes(java.nio.charset.StandardCharsets.UTF_8).length > 72) {
              System.out.println("Mat khau qua dai: toi da 72 byte UTF-8. Hay nhap lai ngan hon.");
              continue;
            }
            confirm = console.readPassword("Nhap lai DUNG mat khau admin vua tao: ");
            if (confirm == null) throw new IllegalStateException("Da huy xac nhan mat khau.");
            if (!Arrays.equals(admin, confirm)) {
              System.out.println("Hai lan nhap KHONG KHOP. Kiem tra Caps Lock/bo go, roi nhap lai ca hai lan.");
              continue;
            }
            env.put("ADMIN_PASSWORD", new String(admin));
            System.out.println("Mat khau hop le. Dang khoi dong de tao bang va tai khoan admin...");
            break;
          } finally {
            Arrays.fill(admin == null ? new char[0] : admin, '\0');
            if (confirm != null) Arrays.fill(confirm, '\0');
          }
        }
      } else env.remove("ADMIN_PASSWORD");
      System.out.println("Starting SQL Server profile. Flyway will create/upgrade tables. Payments are SIMULATED, no money is charged.");
      System.out.println("Open http://localhost:" + port + " after Started UehvivuApplication. Refresh Databases in SSMS to see UEHvivu.");
      Process child = process.start();
      env.remove("DB_PASSWORD"); env.remove("ADMIN_PASSWORD"); properties.clear();
      int exit = child.waitFor();
      if (exit != 0) throw new IllegalStateException("Application exited with code " + exit + ". Read the startup error above.");
    } finally { properties.clear(); }
  }
}

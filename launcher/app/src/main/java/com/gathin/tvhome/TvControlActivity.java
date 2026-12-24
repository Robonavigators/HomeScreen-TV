package com.gathin.tvhome;

import android.app.Activity;
import android.app.ActivityManager;
import android.app.AlertDialog;
import android.content.Intent;
import android.content.pm.ApplicationInfo;
import android.content.pm.PackageInfo;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.StateListDrawable;
import android.net.ConnectivityManager;
import android.net.LinkProperties;
import android.net.Network;
import android.net.NetworkCapabilities;
import android.net.RouteInfo;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Environment;
import android.os.StatFs;
import android.os.SystemClock;
import android.provider.OpenableColumns;
import android.provider.Settings;
import android.text.format.Formatter;
import android.view.Gravity;
import android.view.View;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;
import android.database.Cursor;

import java.net.InetAddress;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/** HomeScreen TV utilities. No process polling, shell commands or network work during Home startup. */
public final class TvControlActivity extends Activity {
    private static final int BG = 0xFF101827, PANEL = 0xFF202C40, INK = 0xFFF8FAFC, MUTED = 0xFFB4C4DA, ACCENT = 0xFF8AB4FF;
    private static final int PICK_FILE = 41;
    private final ExecutorService tasks = Executors.newSingleThreadExecutor();
    private LinearLayout content;
    private String page = "Home";
    private long generation;
    private String appFilter = "All";
    private String fileSummary = "No file selected.";

    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        showHome();
    }
    @Override protected void onDestroy() { generation++; tasks.shutdownNow(); super.onDestroy(); }
    @Override public void onBackPressed() { if ("Home".equals(page)) super.onBackPressed(); else showHome(); }

    private int dp(float value) { return Math.round(getResources().getDisplayMetrics().density * value); }
    private TextView copy(String text, int size, int color, boolean bold) {
        TextView v = new TextView(this); v.setText(text); v.setTextSize(size); v.setTextColor(color);
        if (bold) v.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        v.setPadding(0, dp(5), 0, dp(5)); v.setFocusable(false); return v;
    }
    private GradientDrawable panel(int fill, boolean focused) {
        GradientDrawable d = new GradientDrawable(); d.setColor(fill); d.setCornerRadius(dp(12));
        if (focused) d.setStroke(dp(3), ACCENT); return d;
    }
    private Button button(String label, Runnable action) {
        Button b = new Button(this); b.setText(label); b.setAllCaps(false); b.setTextSize(18); b.setTextColor(INK);
        b.setGravity(Gravity.CENTER_VERTICAL | Gravity.START); b.setPadding(dp(18), dp(10), dp(18), dp(10));
        b.setMinHeight(dp(56)); b.setFocusable(true); b.setFocusableInTouchMode(true); b.setId(View.generateViewId());
        StateListDrawable state = new StateListDrawable();
        state.addState(new int[]{android.R.attr.state_focused}, panel(0xFF304767, true));
        state.addState(new int[]{}, panel(PANEL, false)); b.setBackground(state);
        b.setOnClickListener(v -> action.run()); return b;
    }
    private void addButton(String title, Runnable action) {
        Button b = button(title, action); LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
        lp.topMargin = dp(8); content.addView(b, lp);
    }
    // Keep remote navigation usable even when this screen was opened by touch or a mouse.
    private boolean focusButton(View v) {
        if (v instanceof Button && v.isEnabled()) {
            return v.requestFocus();
        }
        if (v instanceof LinearLayout) {
            LinearLayout row = (LinearLayout) v;
            for (int i = 0; i < row.getChildCount(); i++) {
                if (focusButton(row.getChildAt(i))) return true;
            }
        }
        return false;
    }
    private void firstFocus() {
        if (!focusButton(content)) {
            LinearLayout current = content;
            current.post(() -> {
                if (!isFinishing() && content == current && current.findFocus() == null) {
                    focusButton(current);
                }
            });
        }
    }
    private void page(String title, String message) {
        generation++; page = title;
        ScrollView scroll = new ScrollView(this); scroll.setFillViewport(true); scroll.setBackgroundColor(BG);
        content = new LinearLayout(this); content.setOrientation(LinearLayout.VERTICAL);
        content.setPadding(dp(48), dp(26), dp(48), dp(32)); scroll.addView(content);
        content.addView(copy("HOMESCREEN TV  •  TV CONTROL", 15, ACCENT, true));
        content.addView(copy(title.equals("Home") ? "Your TV. Your control." : title, 32, INK, true));
        content.addView(copy(message, 17, MUTED, false)); setContentView(scroll);
    }
    private void row(String a, Runnable clickA, String b, Runnable clickB) {
        LinearLayout row = new LinearLayout(this); row.setOrientation(LinearLayout.HORIZONTAL);
        for (Button tile : new Button[]{button(a, clickA), button(b, clickB)}) {
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, dp(92), 1);
            lp.topMargin = dp(10); lp.rightMargin = dp(8); row.addView(tile, lp);
        }
        content.addView(row); 
    }
    private void showHome() {
        page("Home", "Manage and diagnose your TV, with optional smart-home controls.");
        row("Applications\nLaunch and inspect apps", () -> showApps("All"), "Storage\nSpace and selected files", this::showStorage);
        row("System\nDevice and memory", this::showSystem, "Network\nLocal connectivity", this::showNetwork);
        row("Launcher settings", () -> launch(new Intent(this, LauncherSettingsActivity.class)), "TV settings", () -> launch(new Intent(Settings.ACTION_SETTINGS)));
        addButton("Home Assistant", () -> launch(new Intent(this, HomeAssistantActivity.class)));
        addButton("About and recovery", this::showAbout); addButton("Back to Home screen", this::finish);
        firstFocus();
    }
    private void showAbout() {
        page("About", "Development build. Based on CleanYourTV, MIT-licensed by Gathin and contributors.");
        content.addView(copy("Created by Rayyan Sharfaz Sait, one of the founders of Robonavigators.", 20, INK, true));
        content.addView(copy("This build does not change the system launcher, disable packages, clear other apps’ caches, install APKs or enable ADB. Use your TV’s own Home settings to choose or restore a launcher when supported. If unavailable, keep the stock launcher and follow its manufacturer’s recovery instructions.", 18, MUTED, false));
        addButton("Open Home settings", () -> launch(new Intent(Settings.ACTION_HOME_SETTINGS)));
        addButton("Back to TV Control", this::showHome); firstFocus();
    }
    private void launch(Intent intent) {
        try { startActivity(intent); }
        catch (RuntimeException e) { Toast.makeText(this, "Not available on this TV.", Toast.LENGTH_SHORT).show(); }
    }
    private void detail(String label, String value) { content.addView(copy(label + ":  " + value, 19, INK, false)); }
    private String bytes(long value) { return Formatter.formatFileSize(this, Math.max(0, value)); }
    private StatFs storage() { return new StatFs(Environment.getDataDirectory().getAbsolutePath()); }
    private void showStorage() {
        page("Storage", "Read-only storage statistics for the internal data volume. Other app caches are not accessible here.");
        try {
            StatFs s = storage(); long total = s.getTotalBytes(), available = s.getAvailableBytes();
            detail("Total", bytes(total)); detail("Available to apps", bytes(available)); detail("Used or reserved", bytes(total - available));
        } catch (RuntimeException e) { detail("Internal storage", "Unavailable"); }
        detail("Selected file", fileSummary);
        addButton("Inspect a permitted file", () -> {
            Intent pick = new Intent(Intent.ACTION_OPEN_DOCUMENT).setType("*/*").addCategory(Intent.CATEGORY_OPENABLE);
            try { startActivityForResult(pick, PICK_FILE); } catch (RuntimeException e) { Toast.makeText(this, "File picker unavailable on this TV.", Toast.LENGTH_SHORT).show(); }
        });
        addButton("Open system storage settings", () -> launch(new Intent(Settings.ACTION_INTERNAL_STORAGE_SETTINGS)));
        addButton("Open system application settings", () -> launch(new Intent(Settings.ACTION_MANAGE_APPLICATIONS_SETTINGS)));
        addButton("Back", this::showHome); firstFocus();
    }
    @Override protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (requestCode != PICK_FILE || resultCode != RESULT_OK || data == null || data.getData() == null) return;
        Uri uri = data.getData(); fileSummary = "Metadata unavailable";
        try (Cursor c = getContentResolver().query(uri, new String[]{OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE}, null, null, null)) {
            if (c != null && c.moveToFirst()) { fileSummary = (c.isNull(0) ? "Selected file" : c.getString(0)) + " • " + (c.isNull(1) ? "Unknown size" : bytes(c.getLong(1))); }
        } catch (RuntimeException ignored) { }
        showStorage();
    }
    private void showSystem() {
        page("System", "Device values reported by Android; unavailable values are not estimated.");
        detail("Manufacturer / model", Build.MANUFACTURER + " / " + Build.MODEL);
        detail("Android", Build.VERSION.RELEASE + " (API " + Build.VERSION.SDK_INT + ")");
        detail("Security patch", Build.VERSION.SECURITY_PATCH.isEmpty() ? "Unavailable" : Build.VERSION.SECURITY_PATCH);
        detail("Supported ABIs", String.join(", ", Build.SUPPORTED_ABIS));
        detail("Available processor cores", String.valueOf(Runtime.getRuntime().availableProcessors()));
        ActivityManager am = (ActivityManager)getSystemService(ACTIVITY_SERVICE);
        if (am != null) { ActivityManager.MemoryInfo m = new ActivityManager.MemoryInfo(); am.getMemoryInfo(m); detail("RAM accessible to kernel", bytes(m.totalMem)); detail("Available RAM", bytes(m.availMem)); }
        android.view.Display display = getWindowManager().getDefaultDisplay();
        android.view.Display.Mode mode = display.getMode();
        detail("Display mode", mode.getPhysicalWidth() + " × " + mode.getPhysicalHeight() + " at " + mode.getRefreshRate() + " Hz");
        long seconds = SystemClock.elapsedRealtime()/1000;
        detail("Uptime", (seconds/3600) + " h " + ((seconds/60)%60) + " min");
        try { detail("Available internal storage", bytes(storage().getAvailableBytes())); } catch (RuntimeException ignored) { detail("Available internal storage", "Unavailable"); }
        detail("CPU temperature and per-app CPU", "Unavailable through this build’s public APIs");
        addButton("Refresh", this::showSystem); addButton("Back", this::showHome); firstFocus();
    }
    private void showNetwork() {
        page("Network", "Read-only snapshot. No public internet request is made until you explicitly press the DNS test.");
        ConnectivityManager cm = (ConnectivityManager)getSystemService(CONNECTIVITY_SERVICE);
        Network network = cm == null ? null : cm.getActiveNetwork();
        NetworkCapabilities caps = network == null ? null : cm.getNetworkCapabilities(network);
        LinkProperties link = network == null ? null : cm.getLinkProperties(network);
        List<String> transports = new ArrayList<>();
        if (caps != null) {
            if (caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI)) transports.add("Wi-Fi");
            if (caps.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET)) transports.add("Ethernet");
            if (caps.hasTransport(NetworkCapabilities.TRANSPORT_VPN)) transports.add("VPN");
        }
        detail("Active network", network == null ? "None" : transports.isEmpty() ? "Other" : String.join(" + ", transports));
        detail("Android internet validation", caps == null ? "Unavailable" : caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED) ? "Validated" : "Not validated");
        if (caps != null && caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_CAPTIVE_PORTAL)) detail("Captive portal", "Reported by Android");
        if (link != null) {
            List<String> addresses = new ArrayList<>(); for (android.net.LinkAddress address : link.getLinkAddresses()) addresses.add(address.toString());
            List<String> dns = new ArrayList<>(); for (InetAddress address : link.getDnsServers()) dns.add(address.getHostAddress());
            List<String> gateways = new ArrayList<>(); for (RouteInfo route : link.getRoutes()) if (route.isDefaultRoute() && route.getGateway()!=null) gateways.add(route.getGateway().getHostAddress());
            detail("IP addresses", addresses.isEmpty() ? "Unavailable" : String.join(", ", addresses));
            detail("DNS", dns.isEmpty() ? "Unavailable" : String.join(", ", dns));
            detail("Default gateways", gateways.isEmpty() ? "Unavailable" : String.join(", ", gateways));
        }
        final TextView result = copy("DNS test not run.", 18, MUTED, false); content.addView(result);
        Button test = button("Test DNS resolution (example.com)", () -> {}); content.addView(test);
        if (network == null) test.setEnabled(false);
        else test.setOnClickListener(v -> {
            test.setEnabled(false); result.setText("Resolving example.com…"); long request = generation;
            tasks.submit(() -> {
                long start = SystemClock.elapsedRealtime(); String message;
                try { InetAddress[] ips = network.getAllByName("example.com"); message = ips.length == 0 ? "No DNS answers" : "DNS resolved in " + (SystemClock.elapsedRealtime()-start) + " ms"; }
                catch (Exception e) { message = "DNS resolution failed. Check the network; this is not a packet-loss measurement."; }
                String finalMessage = message;
                runOnUiThread(() -> { if (!isFinishing() && generation == request) { result.setText(finalMessage); test.setEnabled(true); } });
            });
        });
        addButton("Refresh", this::showNetwork); addButton("Network settings", () -> launch(new Intent(Settings.ACTION_WIFI_SETTINGS))); addButton("Back", this::showHome); firstFocus();
    }
    private static final class AppEntry {
        final String name, pkg, version; final boolean system; final Intent intent;
        AppEntry(String name, String pkg, String version, boolean system, Intent intent) { this.name=name; this.pkg=pkg; this.version=version; this.system=system; this.intent=intent; }
    }
    private List<AppEntry> installedApps() {
        PackageManager pm = getPackageManager(); Map<String, AppEntry> apps = new LinkedHashMap<>();
        for (String category : new String[]{Intent.CATEGORY_LEANBACK_LAUNCHER, Intent.CATEGORY_LAUNCHER}) {
            Intent query = new Intent(Intent.ACTION_MAIN).addCategory(category);
            for (ResolveInfo ri : pm.queryIntentActivities(query, 0)) {
                if (ri.activityInfo==null) continue;
                String pkg=ri.activityInfo.packageName; if (pkg.equals(getPackageName()) || apps.containsKey(pkg)) continue;
                String version="Unavailable";
                try { PackageInfo info=pm.getPackageInfo(pkg, 0); if (info.versionName != null) version=info.versionName; } catch(PackageManager.NameNotFoundException ignored) { }
                boolean system = (ri.activityInfo.applicationInfo.flags & ApplicationInfo.FLAG_SYSTEM) != 0;
                Intent start=new Intent(Intent.ACTION_MAIN).addCategory(category).setClassName(pkg, ri.activityInfo.name);
                apps.put(pkg,new AppEntry(String.valueOf(ri.loadLabel(pm)), pkg, version, system, start));
            }
        }
        List<AppEntry> out=new ArrayList<>(apps.values()); out.sort(Comparator.comparing(a -> a.name, String.CASE_INSENSITIVE_ORDER)); return out;
    }
    private void showApps(String filter) {
        appFilter = filter; page("Applications", "Visible launchable apps only. Android may hide other packages. Select an app for details.");
        row("All applications", () -> showApps("All"), "User-installed", () -> showApps("User"));
        addButton("System applications", () -> showApps("System")); addButton("System app settings", () -> launch(new Intent(Settings.ACTION_MANAGE_APPLICATIONS_SETTINGS))); addButton("Back", this::showHome);
        final TextView loading = copy("Loading " + appFilter.toLowerCase(java.util.Locale.ROOT) + " applications…",18,MUTED,false); content.addView(loading);
        String current = appFilter; long request = generation; firstFocus();
        tasks.submit(() -> {
            List<AppEntry> apps;
            try { apps = installedApps(); } catch (RuntimeException e) { apps = null; }
            List<AppEntry> entries = apps;
            runOnUiThread(() -> {
                if (isFinishing() || generation != request) return;
                if (entries == null) { loading.setText("Apps unavailable on this TV."); return; }
                int count=0;
                for (AppEntry a : entries) if ("All".equals(current) || ("System".equals(current)==a.system)) { addButton(a.name + " • " + a.version, () -> showApp(a)); count++; }
                loading.setText(count + " visible applications");
            });
        });
    }
    private void showApp(AppEntry a) {
        new AlertDialog.Builder(this).setTitle(a.name).setMessage(a.pkg+"\nVersion: "+a.version+"\n"+(a.system?"System app":"User app"))
                .setPositiveButton("Launch", (d,w)->launch(a.intent)).setNeutralButton("App info", (d,w)->launch(new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:"+a.pkg))))
                .setNegativeButton("Back", null).show();
    }
}

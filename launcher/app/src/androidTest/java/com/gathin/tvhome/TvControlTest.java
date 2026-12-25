package com.gathin.tvhome;

import android.content.Intent;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.platform.app.InstrumentationRegistry;
import androidx.test.uiautomator.By;
import androidx.test.uiautomator.UiDevice;
import androidx.test.uiautomator.Until;
import org.junit.Test;
import org.junit.runner.RunWith;
import static org.junit.Assert.*;

/** Remote-only utility navigation; no device/network mutation. */
@RunWith(AndroidJUnit4.class)
public class TvControlTest {
    private static final long TIMEOUT = 7000;
    private final UiDevice device = UiDevice.getInstance(InstrumentationRegistry.getInstrumentation());

    private void open(Class<?> screen) {
        android.content.Context target = InstrumentationRegistry.getInstrumentation().getTargetContext();
        InstrumentationRegistry.getInstrumentation().startActivitySync(new Intent(target, screen).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
        device.waitForIdle();
        assertEquals("com.robonavigators.homescreentv", device.getCurrentPackageName());
    }
    private void capture(String name) {
        android.content.Context target = InstrumentationRegistry.getInstrumentation().getTargetContext();
        device.waitForIdle();
        java.io.File out = new java.io.File(target.getFilesDir(), "ci-" + name + ".png");
        assertTrue("Screenshot failed: " + name, device.takeScreenshot(out) && out.length() > 0);
    }

    private void see(String label) { assertTrue("Missing: " + label, device.wait(Until.hasObject(By.text(label)), TIMEOUT)); }

    private void focus(String label) {
        assertTrue("Remote focus missing: " + label,
                device.wait(Until.hasObject(By.textStartsWith(label).focused(true)), TIMEOUT));
    }

    @Test public void compactHomeAndOptionalDefaultLauncher() {
        android.content.Context target = InstrumentationRegistry.getInstrumentation().getTargetContext();
        assertEquals(5, target.getResources().getInteger(R.integer.columns));
        // A fresh install on CI normally has its stock Home selected. Never change that selection.
        boolean wasDefault = DefaultHomePrompt.isDefaultHome(target);
        target.getSharedPreferences(DefaultHomePrompt.PREFS, android.content.Context.MODE_PRIVATE)
                .edit().remove(DefaultHomePrompt.OFFERED).commit();
        open(MainActivity.class);
        String title = "Make HomeScreen TV your default launcher?";
        if (!wasDefault) {
            see(title);
            capture("default-prompt");
            assertTrue("Decline action should have D-pad focus", device.wait(Until.hasObject(
                    By.text(java.util.regex.Pattern.compile("(?i)not now")).focused(true)), TIMEOUT));
            device.pressDPadCenter();
            assertTrue("Prompt should dismiss", device.wait(Until.gone(By.text(title)), TIMEOUT));
        } else {
            assertFalse("Already-default launch must not prompt", device.hasObject(By.text(title)));
        }
        assertEquals(wasDefault, DefaultHomePrompt.isDefaultHome(target));
        assertTrue(target.getSharedPreferences(DefaultHomePrompt.PREFS, android.content.Context.MODE_PRIVATE)
                .getBoolean(DefaultHomePrompt.OFFERED, false));
        device.pressHome();
        device.waitForIdle();
        // MainActivity is singleTask. A second startActivitySync waits for a new
        // instance that Android will never create; relaunch and verify the real UI instead.
        target.startActivity(new Intent(target, MainActivity.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
        assertTrue("Launcher must return to the foreground", device.wait(Until.hasObject(
                By.res(target.getPackageName(), "btnSettings")), TIMEOUT));
        device.waitForIdle();
        assertEquals(target.getPackageName(), device.getCurrentPackageName());
        assertFalse("Prompt must not reappear after the first decision", device.hasObject(By.text(title)));
        assertEquals(wasDefault, DefaultHomePrompt.isDefaultHome(target));
        assertTrue(device.hasObject(By.res(target.getPackageName(), "btnSmartHome")));
        assertTrue(device.hasObject(By.res(target.getPackageName(), "btnTvControl")));
        capture("launcher");
        // Exercise the newly exposed smart-home entry point, without connecting to any real server.
        device.findObject(By.res(target.getPackageName(), "btnSmartHome")).click();
        see("Home Assistant"); see("Connect to Home Assistant");
        capture("home-assistant-direct");
        device.pressBack();
        assertTrue(device.wait(Until.hasObject(By.res(target.getPackageName(), "btnTvControl")), TIMEOUT));
        device.findObject(By.res(target.getPackageName(), "btnTvControl")).click();
        see("Your TV. Your control.");
        device.pressBack();
        assertTrue(device.wait(Until.hasObject(By.res(target.getPackageName(), "btnTvControl")), TIMEOUT));
    }

    @Test public void dashboardViaSettingsAndBackNavigation() {
        open(LauncherSettingsActivity.class);
        assertTrue(device.wait(Until.hasObject(By.text("TV Control")), TIMEOUT));
        capture("launcher-settings");
        // Open the documented entry point; D-pad-only navigation is then checked across utilities.
        device.findObject(By.text("TV Control")).click();
        see("Your TV. Your control.");
        capture("tv-control");
        focus("Applications"); device.pressDPadCenter(); see("Applications");
        capture("applications");
        device.pressBack(); see("Your TV. Your control.");
        focus("Applications"); device.pressDPadRight(); focus("Storage"); device.pressDPadCenter(); see("Storage");
        assertTrue(device.wait(Until.hasObject(By.textStartsWith("Available to apps:")), TIMEOUT));
        capture("storage");
        device.pressBack(); see("Your TV. Your control.");
        focus("Applications"); device.pressDPadDown(); focus("System"); device.pressDPadCenter(); see("System");
        assertTrue(device.wait(Until.hasObject(By.textStartsWith("Manufacturer / model:")), TIMEOUT));
        capture("system");
        device.pressBack(); see("Your TV. Your control.");
        focus("Applications"); device.pressDPadDown(); focus("System"); device.pressDPadRight(); focus("Network"); device.pressDPadCenter(); see("Network");
        see("DNS test not run.");
        capture("network");
        device.pressBack(); see("Your TV. Your control."); focus("Applications");
        // Remote navigation reaches the optional smart-home panel without a configured server.
        device.pressDPadDown(); focus("System");
        device.pressDPadDown(); focus("Launcher settings");
        device.pressDPadDown(); focus("Home Assistant");
        device.pressDPadCenter(); see("Home Assistant"); see("Connect to Home Assistant");
        see("Not connected. Set up your Home Assistant server.");
        capture("home-assistant");
        // Fixture parsing: accept lights/switches, reject lock entities and mark unknown state.
        try {
            java.util.List<HomeAssistantApi.Device> devices = HomeAssistantApi.parseDevices(
                "[{\"entity_id\":\"light.desk\",\"state\":\"on\",\"attributes\":{\"friendly_name\":\"Desk\"}}," +
                "{\"entity_id\":\"switch.lamp\",\"state\":\"unknown\"}," +
                "{\"entity_id\":\"lock.front_door\",\"state\":\"locked\"}]");
            assertEquals(2, devices.size());
            assertEquals("light.desk", devices.get(0).id);
            assertTrue(devices.get(0).controllable());
            assertFalse(devices.get(1).controllable());
        } catch (Exception e) { throw new AssertionError(e); }
        device.pressBack(); see("Your TV. Your control.");
    }
}

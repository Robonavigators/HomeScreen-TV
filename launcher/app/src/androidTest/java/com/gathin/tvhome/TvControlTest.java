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
    private void see(String label) { assertTrue("Missing: " + label, device.wait(Until.hasObject(By.text(label)), TIMEOUT)); }

    private void focus(String label) {
        assertTrue("Remote focus missing: " + label,
                device.wait(Until.hasObject(By.textStartsWith(label).focused(true)), TIMEOUT));
    }

    @Test public void dashboardViaSettingsAndBackNavigation() {
        open(LauncherSettingsActivity.class);
        assertTrue(device.wait(Until.hasObject(By.text("TV Control")), TIMEOUT));
        // Open the documented entry point; D-pad-only navigation is then checked across utilities.
        device.findObject(By.text("TV Control")).click();
        see("Your TV. Your control.");
        focus("Applications"); device.pressDPadCenter(); see("Applications");
        device.pressBack(); see("Your TV. Your control.");
        focus("Applications"); device.pressDPadRight(); focus("Storage"); device.pressDPadCenter(); see("Storage");
        assertTrue(device.wait(Until.hasObject(By.textStartsWith("Available to apps:")), TIMEOUT));
        device.pressBack(); see("Your TV. Your control.");
        focus("Applications"); device.pressDPadDown(); focus("System"); device.pressDPadCenter(); see("System");
        assertTrue(device.wait(Until.hasObject(By.textStartsWith("Manufacturer / model:")), TIMEOUT));
        device.pressBack(); see("Your TV. Your control.");
        focus("Applications"); device.pressDPadDown(); focus("System"); device.pressDPadRight(); focus("Network"); device.pressDPadCenter(); see("Network");
        see("DNS test not run.");
        device.pressBack(); see("Your TV. Your control."); focus("Applications");
    }
}

package at.mlautner.morlidrive;

import android.Manifest;
import android.app.Activity;
import android.app.Instrumentation;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.content.res.Configuration;
import android.os.Build;
import android.os.Bundle;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import java.util.concurrent.atomic.AtomicBoolean;

public final class SmokeInstrumentation extends Instrumentation {
    private static final String RECEIPT_ID = "9910001";
    private String phase;

    @Override public void onCreate(Bundle arguments) {
        super.onCreate(arguments);
        phase = arguments.getString("phase", "");
        start();
    }

    @Override public void onStart() {
        Bundle result = new Bundle();
        try {
            runChecks();
            result.putString("morlidrive", "PASS " + phase);
            finish(Activity.RESULT_OK, result);
        } catch (Exception | AssertionError failure) {
            result.putString("morlidrive", "FAIL " + failure);
            finish(Activity.RESULT_CANCELED, result);
        }
    }

    private void runChecks() {
        Context context = getTargetContext();
        boolean denied = "denied".equals(phase);
        boolean location = context.checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION)
                == PackageManager.PERMISSION_GRANTED;
        require(location != denied, "Unexpected precise location permission");
        if (Build.VERSION.SDK_INT >= 31) {
            boolean bluetooth = context.checkSelfPermission(Manifest.permission.BLUETOOTH_CONNECT)
                    == PackageManager.PERMISSION_GRANTED;
            require(bluetooth != denied, "Unexpected Bluetooth permission");
        }

        Activity activity = startActivitySync(new Intent(context, MainActivity.class)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
        if (denied) return;

        boolean portrait = "portrait".equals(phase);
        require(portrait || "landscape".equals(phase), "Unknown test phase");
        waitForIdleSync();
        int orientation = activity.getResources().getConfiguration().orientation;
        int expected = portrait ? Configuration.ORIENTATION_PORTRAIT : Configuration.ORIENTATION_LANDSCAPE;
        require(orientation == expected, "Unexpected orientation " + orientation);
        AtomicBoolean setupVisible = new AtomicBoolean();
        runOnMainSync(() -> setupVisible.set(hasSetupButton(activity.getWindow().getDecorView())));
        require(setupVisible.get(), "Setup button missing");

        try (Store db = new Store(context)) {
            require(db.getReadableDatabase().getVersion() == 1, "Unexpected schema version");
            if (portrait) {
                require(db.fuel(1733904000000L, 12345, 28.5, 1.6, 45.6, "Test", true, RECEIPT_ID),
                        "Could not write receipt while offline");
                require(!db.fuel(1733904000000L, 12345, 28.5, 1.6, 45.6, "Test", true, RECEIPT_ID),
                        "Duplicate receipt accepted");
            } else {
                require(db.sum("SELECT COUNT(*) FROM fuel WHERE paperless=? AND liters=?",
                        RECEIPT_ID, "28.5") == 1, "Receipt missing after process restart and reinstall");
            }
        }
    }

    private static boolean hasSetupButton(View view) {
        if (view instanceof Button && "Setup".contentEquals(((Button) view).getText())) return view.isShown();
        if (view instanceof ViewGroup) {
            ViewGroup group = (ViewGroup) view;
            for (int i = 0; i < group.getChildCount(); i++) {
                if (hasSetupButton(group.getChildAt(i))) return true;
            }
        }
        return false;
    }

    private static void require(boolean passed, String message) {
        if (!passed) throw new AssertionError(message);
    }
}

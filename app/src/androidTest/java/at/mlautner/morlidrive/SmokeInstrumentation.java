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
import android.widget.EditText;
import android.widget.TextView;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.Predicate;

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
        if (denied) {
            setText(activity, "z. B. Golf", "Testfahrzeug");
            setText(activity, "z. B. VO 123 AB", "vo 123 ab");
            click(activity, "Profil speichern und starten");
            try (Store db = new Store(context)) {
                require("Testfahrzeug".equals(db.get("vehicle_name", "")), "Vehicle name not saved");
                require("VO 123 AB".equals(db.get("vehicle_plate", "")), "Plate not saved");
            }
            return;
        }

        boolean portrait = "portrait".equals(phase);
        require(portrait || "landscape".equals(phase), "Unknown test phase");
        waitForIdleSync();
        int orientation = activity.getResources().getConfiguration().orientation;
        int expected = portrait ? Configuration.ORIENTATION_PORTRAIT : Configuration.ORIENTATION_LANDSCAPE;
        require(orientation == expected, "Unexpected orientation " + orientation);
        require(visibleText(activity, "Testfahrzeug · VO 123 AB"), "Vehicle profile missing after restart");
        click(activity, "Einstellungen");
        click(activity, "Dawarich");
        require(visibleText(activity, "API-Schlüssel"), "Dawarich settings missing");
        String dawUrl = "https://dawarich.example.invalid";
        if (portrait) {
            setText(activity, "https://dawarich.example.at", dawUrl);
            setText(activity, "Leer lassen, um den gespeicherten Schlüssel zu behalten", "instrumentation-only");
            click(activity, "Dawarich speichern");
        }
        try (Store db = new Store(context)) {
            require(dawUrl.equals(db.get("dawarich_url", "")), "Dawarich URL missing");
            try {
                ApiCredentials stored = new ApiCredentials(context, "dawarich");
                require("instrumentation-only".equals(stored.load(dawUrl)), "Encrypted Dawarich key missing");
            } catch (Exception e) {
                throw new AssertionError("Could not read the encrypted test key", e);
            }
        }
        click(activity, "Tanken");
        if (visibleText(activity, "Ich bin im Stand")) click(activity, "Ich bin im Stand");
        click(activity, "Paperless-Belege öffnen");
        require(visibleText(activity, "Offene Belege"), "Paperless inbox missing");
        click(activity, "Paperless-Einstellungen");
        require(visibleText(activity, "API-Token"), "Paperless settings missing");
        click(activity, "Fahren");
        require(visibleText(activity, "GPS-Tacho"), "Driving page missing");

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

    private void click(Activity activity, String text) {
        AtomicBoolean clicked = new AtomicBoolean();
        runOnMainSync(() -> {
            View button = find(activity.getWindow().getDecorView(), v -> v instanceof Button
                    && text.contentEquals(((Button) v).getText()));
            if (button != null) clicked.set(button.performClick());
        });
        require(clicked.get(), "Button missing or inactive: " + text);
        waitForIdleSync();
    }

    private void setText(Activity activity, String hint, String text) {
        AtomicBoolean changed = new AtomicBoolean();
        runOnMainSync(() -> {
            View field = find(activity.getWindow().getDecorView(), v -> v instanceof EditText
                    && hint.contentEquals(((EditText) v).getHint()));
            if (field != null) {
                ((EditText) field).setText(text);
                changed.set(true);
            }
        });
        require(changed.get(), "Field missing: " + hint);
    }

    private boolean visibleText(Activity activity, String text) {
        AtomicReference<View> result = new AtomicReference<>();
        runOnMainSync(() -> result.set(find(activity.getWindow().getDecorView(), v -> v instanceof TextView
                && text.contentEquals(((TextView) v).getText()))));
        return result.get() != null;
    }

    private static View find(View view, Predicate<View> match) {
        if (!view.isShown()) return null;
        if (match.test(view)) return view;
        if (view instanceof ViewGroup) {
            ViewGroup group = (ViewGroup) view;
            for (int i = 0; i < group.getChildCount(); i++) {
                View result = find(group.getChildAt(i), match);
                if (result != null) return result;
            }
        }
        return null;
    }

    private static void require(boolean passed, String message) {
        if (!passed) throw new AssertionError(message);
    }
}

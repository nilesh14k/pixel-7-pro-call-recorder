package kumars.nilesh.callrecorder;

import java.util.ArrayList;
import java.util.List;

/**
 * Configuration for different calling apps
 * Defines which apps to monitor and how to find their record buttons
 */
public class AppConfig {

    /**
     * Configuration for a single app
     */
    public static class App {
        public String packageName;
        public String appName;
        public boolean hasRecording;
        public boolean needsMenu;  // Does it need to open a menu first?
        public String menuButton;  // Text/desc of menu button (like "Call Assist")
        public String[] recordButtonTexts;
        public String[] recordButtonDescriptions;
        public String[] recordButtonIds;

        public App(String packageName, String appName, boolean hasRecording) {
            this.packageName = packageName;
            this.appName = appName;
            this.hasRecording = hasRecording;
            this.needsMenu = false;
            this.recordButtonTexts = new String[0];
            this.recordButtonDescriptions = new String[0];
            this.recordButtonIds = new String[0];
        }
    }

    /**
     * List of all supported apps
     */
    public static List<App> getSupportedApps() {
        List<App> apps = new ArrayList<>();

        // Google Phone (Pixel built-in)
        App googlePhone = new App(
            "com.google.android.dialer",
            "Google Phone",
            true
        );
        googlePhone.needsMenu = true;
        googlePhone.menuButton = "Call Assist";
        googlePhone.recordButtonTexts = new String[]{
            "Call Recording",
            "Record your call",
            "Record",
            "Start recording"
        };
        googlePhone.recordButtonDescriptions = new String[]{
            "Call Recording",
            "Record your call",
            "Start call recording"
        };
        googlePhone.recordButtonIds = new String[]{
            "record",
            "call_record"
        };
        apps.add(googlePhone);

        // WhatsApp (NO built-in recording)
        App whatsapp = new App(
            "com.whatsapp",
            "WhatsApp",
            false  // WhatsApp doesn't have built-in recording!
        );
        apps.add(whatsapp);

        // Telegram (HAS recording in some regions)
        App telegram = new App(
            "org.telegram.messenger",
            "Telegram",
            true
        );
        telegram.needsMenu = false;  // Direct button
        telegram.recordButtonTexts = new String[]{
            "Start Recording",
            "Record",
            "Start Voice Recording"
        };
        telegram.recordButtonDescriptions = new String[]{
            "Start recording",
            "Record call"
        };
        apps.add(telegram);

        // Google Duo (deprecated, but some still use)
        App duo = new App(
            "com.google.android.apps.tachyon",
            "Google Duo",
            false  // Duo doesn't have recording
        );
        apps.add(duo);

        // Zoom
        App zoom = new App(
            "us.zoom.videomeetings",
            "Zoom",
            true  // Only hosts can record
        );
        zoom.needsMenu = false;
        zoom.recordButtonTexts = new String[]{
            "Record",
            "Start Recording",
            "Record to the Cloud",
            "Record on this Computer"
        };
        zoom.recordButtonDescriptions = new String[]{
            "Record",
            "Start recording"
        };
        apps.add(zoom);

        // Google Meet
        App meet = new App(
            "com.google.android.apps.meetings",
            "Google Meet",
            true  // Paid feature only
        );
        meet.needsMenu = false;
        meet.recordButtonTexts = new String[]{
            "Start recording",
            "Record meeting"
        };
        apps.add(meet);

        // Microsoft Teams
        App teams = new App(
            "com.microsoft.teams",
            "Microsoft Teams",
            true  // Paid feature
        );
        teams.needsMenu = false;
        teams.recordButtonTexts = new String[]{
            "Start recording",
            "Record"
        };
        apps.add(teams);

        // Skype
        App skype = new App(
            "com.skype.raider",
            "Skype",
            true
        );
        skype.needsMenu = false;
        skype.recordButtonTexts = new String[]{
            "Start recording",
            "Record call"
        };
        apps.add(skype);

        // Facebook Messenger (NO recording)
        App messenger = new App(
            "com.facebook.orca",
            "Messenger",
            false
        );
        apps.add(messenger);

        // Instagram (NO recording)
        App instagram = new App(
            "com.instagram.android",
            "Instagram",
            false
        );
        apps.add(instagram);

        // Snapchat (NO recording)
        App snapchat = new App(
            "com.snapchat.android",
            "Snapchat",
            false
        );
        apps.add(snapchat);

        // Discord
        App discord = new App(
            "com.discord",
            "Discord",
            false  // No built-in recording for regular users
        );
        apps.add(discord);

        // Viber
        App viber = new App(
            "com.viber.voip",
            "Viber",
            false  // No built-in recording
        );
        apps.add(viber);

        // Signal
        App signal = new App(
            "org.thoughtcrime.securesms",
            "Signal",
            false  // No recording (privacy-focused)
        );
        apps.add(signal);

        return apps;
    }

    /**
     * Get config for a specific package
     */
    public static App getAppConfig(String packageName) {
        for (App app : getSupportedApps()) {
            if (app.packageName.equals(packageName)) {
                return app;
            }
        }
        return null;
    }

    /**
     * Get all package names to monitor
     */
    public static String[] getAllPackageNames() {
        List<App> apps = getSupportedApps();
        String[] packages = new String[apps.size()];
        for (int i = 0; i < apps.size(); i++) {
            packages[i] = apps.get(i).packageName;
        }
        return packages;
    }

    /**
     * Get only apps that have recording capability
     */
    public static List<App> getAppsWithRecording() {
        List<App> result = new ArrayList<>();
        for (App app : getSupportedApps()) {
            if (app.hasRecording) {
                result.add(app);
            }
        }
        return result;
    }
}

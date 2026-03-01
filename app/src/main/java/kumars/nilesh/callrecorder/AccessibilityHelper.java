package kumars.nilesh.callrecorder;

import android.content.Context;
import android.content.Intent;
import android.provider.Settings;
import android.accessibilityservice.AccessibilityServiceInfo;
import android.view.accessibility.AccessibilityManager;

import java.util.List;

/**
 * Helper class for managing accessibility services
 */
public class AccessibilityHelper {

    /**
     * Check if the AutoClickRecordService (Google Phone) is enabled
     */
    public static boolean isAutoClickServiceEnabled(Context context) {
        return isServiceEnabled(context, AutoClickRecordService.class);
    }

    /**
     * Check if a specific accessibility service is enabled
     */
    private static boolean isServiceEnabled(Context context, Class<?> serviceClass) {
        // First try using Settings.Secure (most reliable method)
        String serviceName = context.getPackageName() + "/" + serviceClass.getName();

        try {
            String enabledServices = Settings.Secure.getString(
                    context.getContentResolver(),
                    Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES);

            if (enabledServices != null) {
                // The setting contains a colon-separated list of enabled services
                if (enabledServices.contains(serviceName)) {
                    return true;
                }
                // Also check with just the simple class name
                String simpleServiceName = context.getPackageName() + "/." + serviceClass.getSimpleName();
                if (enabledServices.contains(simpleServiceName)) {
                    return true;
                }
            }
        } catch (Exception e) {
            // Fall through to AccessibilityManager method
        }

        // Fallback: Use AccessibilityManager
        AccessibilityManager am = (AccessibilityManager) context.getSystemService(Context.ACCESSIBILITY_SERVICE);
        if (am == null) {
            return false;
        }

        List<AccessibilityServiceInfo> enabledServices = am.getEnabledAccessibilityServiceList(
                AccessibilityServiceInfo.FEEDBACK_ALL_MASK);

        String packageName = context.getPackageName();
        String className = serviceClass.getName();
        String simpleClassName = serviceClass.getSimpleName();

        for (AccessibilityServiceInfo service : enabledServices) {
            String serviceId = service.getId();
            if (serviceId != null) {
                // Check various formats the service ID might come in
                if (serviceId.contains(packageName) &&
                    (serviceId.contains(className) || serviceId.contains(simpleClassName))) {
                    return true;
                }
            }
        }

        return false;
    }

    /**
     * Legacy method - checks if AutoClick service is enabled
     */
    public static boolean isAccessibilityServiceEnabled(Context context) {
        return isAutoClickServiceEnabled(context);
    }

    /**
     * Open accessibility settings to allow user to enable the services
     */
    public static void openAccessibilitySettings(Context context) {
        Intent intent = new Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS);
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        context.startActivity(intent);
    }

    /**
     * Get the status message for the Google Phone auto-click service
     */
    public static String getStatusMessage(Context context) {
        if (isAutoClickServiceEnabled(context)) {
            return "ENABLED - Auto-clicks record button when calls connect.";
        } else {
            return "DISABLED - Enable to auto-record phone calls.";
        }
    }
}

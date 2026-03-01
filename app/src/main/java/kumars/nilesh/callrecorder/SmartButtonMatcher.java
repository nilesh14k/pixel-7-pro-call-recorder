package kumars.nilesh.callrecorder;

import android.util.Log;
import android.view.accessibility.AccessibilityNodeInfo;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;

/**
 * Smart matching algorithm for finding record buttons even when UI changes
 *
 * Key Features:
 * - Always requires "record" keyword (future-proof)
 * - Word order independent ("Call Recording" = "Recording Call")
 * - Handles variations ("Record", "Recording", "Recorded")
 * - Scores matches by confidence
 * - Adapts to UI changes
 */
public class SmartButtonMatcher {
    private static final String TAG = "SmartButtonMatcher";

    // CRITICAL KEYWORD - Must always be present
    private static final String REQUIRED_KEYWORD = "record";

    // High-value keywords that boost match confidence
    private static final String[] POSITIVE_KEYWORDS = {
        "record", "recording", "recorder", "recorded",  // Core keywords
        "call", "audio", "voice",                       // Context keywords
        "start", "begin", "capture",                    // Action keywords
        "save", "log"                                   // Related keywords
    };

    // Keywords that decrease match confidence (not what we want)
    private static final String[] NEGATIVE_KEYWORDS = {
        "stop", "end", "delete", "remove", "cancel",
        "pause", "decline", "reject", "mute",
        "speaker", "bluetooth", "keypad", "hold"
    };

    // Minimum score required for a match (0-100 scale)
    private static final int MINIMUM_MATCH_SCORE = 40;

    /**
     * Check if a node is likely a record button using smart matching
     * @param node The node to check
     * @return Match score (0-100), or 0 if not a match
     */
    public static int getMatchScore(AccessibilityNodeInfo node) {
        if (node == null) {
            return 0;
        }

        String text = getNodeText(node);
        String contentDesc = getNodeContentDescription(node);
        String viewId = getNodeViewId(node);

        // Combine all text sources
        String combinedText = (text + " " + contentDesc + " " + viewId).toLowerCase(Locale.ROOT);

        // CRITICAL: Must contain "record" keyword
        if (!containsRecordKeyword(combinedText)) {
            return 0; // Immediate rejection
        }

        // Calculate match score
        int score = calculateMatchScore(combinedText, text, contentDesc, viewId);

        if (score >= MINIMUM_MATCH_SCORE) {
            Log.d(TAG, String.format("MATCH FOUND (Score: %d/100)", score));
            Log.d(TAG, "  Text: '" + text + "'");
            Log.d(TAG, "  Desc: '" + contentDesc + "'");
            Log.d(TAG, "  ID: '" + viewId + "'");
            Log.d(TAG, "  Combined: '" + combinedText + "'");
        }

        return score;
    }

    /**
     * Check if text contains "record" keyword or variations
     */
    private static boolean containsRecordKeyword(String text) {
        if (text == null || text.isEmpty()) {
            return false;
        }

        text = text.toLowerCase(Locale.ROOT);

        // Direct match
        if (text.contains(REQUIRED_KEYWORD)) {
            return true;
        }

        // Variations: recording, recorder, recorded, records
        String[] variations = {"recording", "recorder", "recorded", "records", "recordar"};
        for (String variation : variations) {
            if (text.contains(variation)) {
                return true;
            }
        }

        return false;
    }

    /**
     * Calculate match score based on multiple factors
     */
    private static int calculateMatchScore(String combined, String text, String contentDesc, String viewId) {
        int score = 0;

        // Factor 1: Contains "record" keyword (already verified, but boost score)
        if (combined.contains("record")) {
            score += 30; // Base score for having the keyword
        }

        // Factor 2: Positive keywords (each adds to score)
        for (String keyword : POSITIVE_KEYWORDS) {
            if (combined.contains(keyword)) {
                score += 10;
            }
        }

        // Factor 3: Negative keywords (each reduces score)
        for (String keyword : NEGATIVE_KEYWORDS) {
            if (combined.contains(keyword)) {
                score -= 15;
            }
        }

        // Factor 4: Specific high-confidence phrases (exact matches worth more)
        String[] highConfidencePhrases = {
            "call recording",
            "record call",
            "record your call",
            "start recording",
            "begin recording",
            "recording call",
            "call recorder"
        };

        for (String phrase : highConfidencePhrases) {
            if (combined.contains(phrase)) {
                score += 20; // Bonus for exact phrase match
            }
        }

        // Factor 5: Text in primary field (more reliable than desc or id)
        if (text != null && !text.isEmpty()) {
            String textLower = text.toLowerCase(Locale.ROOT);
            if (textLower.contains("record")) {
                score += 10; // Bonus for visible text
            }
        }

        // Factor 6: Short text is better (more likely to be a button label)
        if (text != null && text.length() > 0 && text.length() < 50) {
            score += 5;
        }

        // Factor 7: View ID suggests recording functionality
        if (viewId != null) {
            String idLower = viewId.toLowerCase(Locale.ROOT);
            if (idLower.contains("record")) {
                score += 15; // View IDs are reliable
            }
        }

        // Factor 8: Word order independent matching
        // "Call Recording" = "Recording Call" = "Record Call" etc.
        List<String> words = extractWords(combined);
        if (containsWords(words, "call", "record")) {
            score += 15; // Has both key words regardless of order
        }

        // Ensure score is in valid range
        return Math.max(0, Math.min(100, score));
    }

    /**
     * Extract individual words from text
     */
    private static List<String> extractWords(String text) {
        if (text == null || text.isEmpty()) {
            return new ArrayList<>();
        }

        // Split by spaces, punctuation, etc.
        String[] parts = text.toLowerCase(Locale.ROOT).split("[\\s\\-_\\.]+");
        List<String> words = new ArrayList<>();

        for (String part : parts) {
            if (part != null && part.length() > 2) { // Ignore very short words
                words.add(part);
            }
        }

        return words;
    }

    /**
     * Check if word list contains all specified words (order independent)
     */
    private static boolean containsWords(List<String> words, String... requiredWords) {
        for (String required : requiredWords) {
            boolean found = false;
            for (String word : words) {
                if (word.contains(required) || required.contains(word)) {
                    found = true;
                    break;
                }
            }
            if (!found) {
                return false;
            }
        }
        return true;
    }

    /**
     * Get text from node, handling null safely
     */
    private static String getNodeText(AccessibilityNodeInfo node) {
        if (node == null) return "";
        CharSequence text = node.getText();
        return text != null ? text.toString() : "";
    }

    /**
     * Get content description from node, handling null safely
     */
    private static String getNodeContentDescription(AccessibilityNodeInfo node) {
        if (node == null) return "";
        CharSequence desc = node.getContentDescription();
        return desc != null ? desc.toString() : "";
    }

    /**
     * Get view ID from node, handling null safely
     */
    private static String getNodeViewId(AccessibilityNodeInfo node) {
        if (node == null) return "";
        String id = node.getViewIdResourceName();
        return id != null ? id : "";
    }

    /**
     * Check if text is similar enough (for typo tolerance)
     * Simple Levenshtein-like similarity check
     */
    private static boolean isSimilar(String a, String b) {
        if (a == null || b == null) return false;
        if (a.equals(b)) return true;

        a = a.toLowerCase(Locale.ROOT);
        b = b.toLowerCase(Locale.ROOT);

        // One contains the other
        if (a.contains(b) || b.contains(a)) {
            return true;
        }

        // Simple character overlap check
        int matches = 0;
        int minLength = Math.min(a.length(), b.length());

        for (int i = 0; i < minLength; i++) {
            if (a.charAt(i) == b.charAt(i)) {
                matches++;
            }
        }

        // At least 70% character match
        return (matches * 100 / minLength) >= 70;
    }

    /**
     * Get human-readable explanation of why a match was found
     */
    public static String getMatchExplanation(AccessibilityNodeInfo node) {
        if (node == null) return "Node is null";

        int score = getMatchScore(node);
        if (score == 0) {
            return "No match: 'record' keyword not found";
        }

        StringBuilder explanation = new StringBuilder();
        explanation.append("Match Score: ").append(score).append("/100\n");

        String text = getNodeText(node);
        String desc = getNodeContentDescription(node);
        String id = getNodeViewId(node);

        if (!text.isEmpty()) {
            explanation.append("Text: '").append(text).append("'\n");
        }
        if (!desc.isEmpty()) {
            explanation.append("Description: '").append(desc).append("'\n");
        }
        if (!id.isEmpty()) {
            explanation.append("ID: '").append(id).append("'\n");
        }

        explanation.append("Contains 'record' keyword: YES\n");

        return explanation.toString();
    }
}

package org.flowengine.common.core.utils;

/**
 * CharSequence utility class
 *
 * @author 陈伟华
 */
public class CharSequenceUtils {

    /**
     * Converts a CharSequence to upper case
     */
    public static String upperCase(final CharSequence str) {
        if (str == null) {
            return null;
        }
        return str.toString().toUpperCase();
    }

    /**
     * Converts a CharSequence to lower case
     */
    public static String lowerCase(final CharSequence str) {
        if (str == null) {
            return null;
        }
        return str.toString().toLowerCase();
    }

    /**
     * Checks if a CharSequence is empty (null or length 0)
     */
    public static boolean isEmpty(final CharSequence cs) {
        return cs == null || cs.length() == 0;
    }

    /**
     * Gets a subsequence safely
     */
    public static CharSequence subSequence(final CharSequence seq, int start, int end) {
        if (seq == null) {
            return null;
        }
        return seq.subSequence(start, end);
    }
}

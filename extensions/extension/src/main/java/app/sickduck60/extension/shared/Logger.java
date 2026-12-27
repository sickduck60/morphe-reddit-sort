package app.sickduck60.extension.shared;

import android.util.Log;

/**
 * Lightweight logging helper mirroring Morphe's {@code Logger.printException} contract for
 * extension runtime hooks.
 */
@SuppressWarnings("unused")
public final class Logger {

    private static final String LOG_TAG = "MorpheMediaSort";

    @FunctionalInterface
    public interface LogMessage {
        String buildMessageString();
    }

    private Logger() {
    }

    public static void printException(LogMessage messageFunction) {
        printException(messageFunction, null);
    }

    public static void printException(LogMessage messageFunction, Throwable ex) {
        String message;
        try {
            message = messageFunction != null ? messageFunction.buildMessageString() : "";
        } catch (Throwable msgEx) {
            message = "<failed to build log message: " + msgEx + ">";
        }
        if (ex != null) {
            Log.e(LOG_TAG, message, ex);
        } else {
            Log.e(LOG_TAG, message);
        }
    }
}

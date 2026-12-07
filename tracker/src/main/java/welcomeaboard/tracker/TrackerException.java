package welcomeaboard.tracker;

/** A failure the user can act on; Main prints its message and exits with 1. */
final class TrackerException extends RuntimeException {

    TrackerException(String message) {
        super(message);
    }
}

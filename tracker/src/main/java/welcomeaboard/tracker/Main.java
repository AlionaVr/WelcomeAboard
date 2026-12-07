package welcomeaboard.tracker;

import java.nio.file.Files;
import java.nio.file.Path;

/**
 * Tracker client for ERPNext Projects over REST, run by tracker/update.sh and tracker/load.sh:
 *   java -jar tracker/target/tracker.jar update changes.json | load docs/tasks.csv
 * Settings come from the environment, never from arguments: TRACKER_URL (the site), TRACKER_API_TOKEN (the owner's
 * api_key:api_secret) and TRACKER_OWNER (the owner's login, which the token must belong to).
 */
public final class Main {

    private Main() {
    }

    public static void main(String[] args) {
        try {
            if (args.length != 2 || !(args[0].equals("update") || args[0].equals("load"))) {
                throw new TrackerException("usage: tracker.jar update <changes.json> | load <tasks.csv>");
            }
            Path file = Path.of(args[1]);
            if (!Files.isRegularFile(file)) {
                throw new TrackerException("no file " + file);
            }
            Frappe frappe = new Frappe(System.getenv("TRACKER_URL"), System.getenv("TRACKER_API_TOKEN"));
            String owner = System.getenv("TRACKER_OWNER");
            if (args[0].equals("update")) {
                Update.run(frappe, owner, file);
            } else {
                Load.run(frappe, owner, file);
            }
        } catch (TrackerException e) {
            System.err.println("ERROR: " + e.getMessage());
            System.exit(1);
        }
    }
}

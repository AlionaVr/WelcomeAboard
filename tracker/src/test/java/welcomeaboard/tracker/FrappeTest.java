package welcomeaboard.tracker;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;

import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import java.io.IOException;
import java.net.InetSocketAddress;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class FrappeTest {

    static final String TOKEN = "key123:secret456";

    HttpServer server;
    final List<String> seen = new ArrayList<>();
    int status = 200;
    String answer = "{}";

    @BeforeEach
    void start() throws IOException {
        server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/", this::handle);
        server.start();
    }

    @AfterEach
    void stop() {
        server.stop(0);
    }

    private void handle(HttpExchange exchange) throws IOException {
        String body = new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8);
        seen.add(exchange.getRequestMethod() + " " + URLDecoder.decode(exchange.getRequestURI().getRawPath()
                + (exchange.getRequestURI().getRawQuery() == null ? "" : "?" + exchange.getRequestURI().getRawQuery()),
                StandardCharsets.UTF_8));
        seen.add(exchange.getRequestHeaders().getFirst("Authorization") + " | "
                + exchange.getRequestHeaders().getFirst("Content-Type") + " | " + body);
        byte[] bytes = answer.getBytes(StandardCharsets.UTF_8);
        exchange.sendResponseHeaders(status, bytes.length);
        exchange.getResponseBody().write(bytes);
        exchange.close();
    }

    Frappe client() {
        return new Frappe("http://127.0.0.1:" + server.getAddress().getPort() + "/", TOKEN);
    }

    @Test
    void sendsTheTokenAndJsonBody() {
        answer = "{\"message\": \"owner@example.com\"}";
        assertEquals("owner@example.com", client().loggedUser());
        assertEquals(List.of("POST /api/method/frappe.auth.get_logged_user", "token " + TOKEN + " | null | "), seen);

        answer = "{\"data\": {\"name\": \"TASK-1\", \"modified\": \"m2\"}}";
        client().update("Task", "TASK-1", Frappe.JSON.createObjectNode().put("status", "Working"));
        assertEquals("PUT /api/resource/Task/TASK-1", seen.get(2));
        assertEquals("token " + TOKEN + " | application/json | {\"status\":\"Working\"}", seen.get(3));
    }

    @Test
    void listsEveryRow() {
        answer = "{\"data\": [{\"name\": \"a\"}, {\"name\": \"b\"}]}";
        assertEquals(2, client().list("Custom DocPerm", List.of(Frappe.filter("role", "=", "Tracker Reader")),
                List.of("name"), "name asc").size());
        assertEquals("GET /api/resource/Custom DocPerm?fields=[\"name\"]&filters=[[\"role\",\"=\",\"Tracker Reader\"]]"
                + "&order_by=name asc&limit_page_length=0", seen.get(0));
    }

    @Test
    void reportsFrappeErrorsWithoutTheToken() {
        status = 417;
        answer = "{\"exc_type\": \"ValidationError\", \"exception\": \"frappe.exceptions.ValidationError: x\","
                + " \"_server_messages\": \"[\\\"{\\\\\\\"message\\\\\\\": \\\\\\\"Cannot close <strong>TASK-1</strong>\\\\\\\"}\\\"]\"}";
        String message = assertThrows(TrackerException.class, () -> client().get("Task", "TASK-1")).getMessage();
        assertEquals("GET /api/resource/Task/TASK-1: HTTP 417 ValidationError: Cannot close TASK-1", message);
        assertFalse(message.contains("secret456"));

        status = 401;
        answer = "{\"exc_type\": \"AuthenticationError\"}"; // what the site answers to a wrong token
        assertEquals("POST /api/method/frappe.auth.get_logged_user: HTTP 401 AuthenticationError",
                assertThrows(TrackerException.class, () -> client().loggedUser()).getMessage());
    }

    @Test
    void refusesPlainHttpBeyondThisMachineAndMalformedTokens() {
        assertEquals("https://erp.example.com", Frappe.baseUri("https://erp.example.com/").toString());
        assertEquals("http://erp.localhost:8000", Frappe.baseUri("http://erp.localhost:8000").toString());
        assertThrows(TrackerException.class, () -> Frappe.baseUri("http://erp.example.com"));
        assertThrows(TrackerException.class, () -> Frappe.baseUri("https://erp.example.com/app"));
        assertThrows(TrackerException.class, () -> Frappe.baseUri(null));
        assertThrows(TrackerException.class, () -> new Frappe("https://erp.example.com", "only-a-key"));
        assertThrows(TrackerException.class, () -> new Frappe("https://erp.example.com", null));
    }
}

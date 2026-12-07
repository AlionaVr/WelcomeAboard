package welcomeaboard.tracker;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;
import java.io.IOException;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * Minimal client for the Frappe v15 REST API (/api/resource and /api/method), authenticated with a user's API token.
 * Every request runs as the token's user, so ERPNext records that user as author (Version, Comment, ToDo, modified_by).
 * The token is only ever put in the Authorization header; errors carry Frappe's message, never the request.
 */
final class Frappe {

    static final ObjectMapper JSON = new ObjectMapper();
    private static final Set<String> LOCAL_HOSTS = Set.of("localhost", "127.0.0.1", "::1", "[::1]");

    private final URI base;
    private final String authorization;
    private final HttpClient http;

    /** @param token "api_key:api_secret", as the desk's "Copy token to clipboard" gives it */
    Frappe(String baseUrl, String token) {
        this.base = baseUri(baseUrl);
        if (token == null || !token.matches("[^:\\s]+:[^:\\s]+")) {
            throw new TrackerException("TRACKER_API_TOKEN must be <api_key>:<api_secret>");
        }
        this.authorization = "token " + token;
        this.http = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(10)).build();
    }

    /** The base URL without a trailing slash; plain http only for this machine, so the key never crosses a network in clear. */
    static URI baseUri(String url) {
        URI uri;
        try {
            uri = URI.create(url == null ? "" : url.replaceAll("/+$", ""));
        } catch (IllegalArgumentException e) {
            throw new TrackerException("TRACKER_URL is not a URL");
        }
        String host = uri.getHost();
        boolean local = host != null && (LOCAL_HOSTS.contains(host) || host.endsWith(".localhost"));
        if (host == null || uri.getRawPath() != null && !uri.getRawPath().isEmpty() || uri.getQuery() != null
                || !("https".equals(uri.getScheme()) || "http".equals(uri.getScheme()) && local)) {
            throw new TrackerException(
                    "TRACKER_URL must be https://<host> (http only for localhost), for example https://erp.example.com");
        }
        return uri;
    }

    /** The user the token belongs to. */
    String loggedUser() {
        return method("frappe.auth.get_logged_user", null).asText();
    }

    /** POST /api/method/{name} with a JSON body; returns "message". */
    JsonNode method(String name, ObjectNode body) {
        return send("POST", "/api/method/" + name, Map.of(), body).path("message");
    }

    /** GET /api/method/{name}; returns the whole response (some methods answer outside "message"). */
    JsonNode methodGet(String name, Map<String, String> query) {
        return send("GET", "/api/method/" + name, query, null);
    }

    /** Every row of a doctype that matches the filters (no page limit), with the given fields. */
    List<JsonNode> list(String doctype, List<List<Object>> filters, List<String> fields, String orderBy) {
        Map<String, String> query = new LinkedHashMap<>();
        query.put("fields", write(fields));
        query.put("filters", write(filters));
        if (orderBy != null) {
            query.put("order_by", orderBy);
        }
        query.put("limit_page_length", "0"); // 0 = no limit; the default is 20
        List<JsonNode> rows = new ArrayList<>();
        send("GET", resource(doctype), query, null).path("data").forEach(rows::add);
        return rows;
    }

    boolean exists(String doctype, List<List<Object>> filters) {
        return !list(doctype, filters, List.of("name"), null).isEmpty();
    }

    JsonNode get(String doctype, String name) {
        return send("GET", resource(doctype) + "/" + segment(name), Map.of(), null).path("data");
    }

    JsonNode insert(String doctype, ObjectNode doc) {
        return send("POST", resource(doctype), Map.of(), doc).path("data");
    }

    /**
     * Saves the given fields of a document (PUT). Pass the "modified" value you read: Frappe then refuses the save
     * if someone changed the document since, as the desk does. Child tables are replaced by the rows sent.
     */
    JsonNode update(String doctype, String name, ObjectNode fields) {
        return send("PUT", resource(doctype) + "/" + segment(name), Map.of(), fields).path("data");
    }

    static List<Object> filter(String field, String operator, Object value) {
        return List.of(field, operator, value);
    }

    private static String resource(String doctype) {
        return "/api/resource/" + segment(doctype);
    }

    private JsonNode send(String verb, String path, Map<String, String> query, ObjectNode body) {
        String queryString = query.entrySet().stream()
                .map(e -> e.getKey() + "=" + URLEncoder.encode(e.getValue(), StandardCharsets.UTF_8))
                .collect(Collectors.joining("&"));
        URI uri = base.resolve(path + (queryString.isEmpty() ? "" : "?" + queryString));
        HttpRequest.Builder request = HttpRequest.newBuilder(uri)
                .timeout(Duration.ofSeconds(60))
                .header("Authorization", authorization)
                .header("Accept", "application/json");
        if (body == null) {
            request.method(verb, HttpRequest.BodyPublishers.noBody());
        } else {
            request.header("Content-Type", "application/json")
                    .method(verb, HttpRequest.BodyPublishers.ofString(write(body)));
        }
        HttpResponse<String> response;
        try {
            response = http.send(request.build(), HttpResponse.BodyHandlers.ofString());
        } catch (IOException e) {
            throw new TrackerException(verb + " " + base + path + ": " + e);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new TrackerException(verb + " " + base + path + ": interrupted");
        }
        JsonNode json = parse(response.body());
        if (response.statusCode() / 100 != 2) {
            throw new TrackerException(verb + " " + path + ": HTTP " + response.statusCode() + " " + errorOf(json));
        }
        if (json == null) {
            throw new TrackerException(verb + " " + path + ": the answer is not JSON; is TRACKER_URL the ERPNext site?");
        }
        return json;
    }

    /** Frappe's error as one line: exception type and the messages it showed, HTML tags removed. */
    static String errorOf(JsonNode json) {
        if (json == null) {
            return "(no JSON body)";
        }
        List<String> parts = new ArrayList<>();
        JsonNode serverMessages = parse(json.path("_server_messages").asText(""));
        if (serverMessages != null) {
            for (JsonNode encoded : serverMessages) {
                JsonNode message = parse(encoded.asText());
                parts.add(message != null ? message.path("message").asText(encoded.asText()) : encoded.asText());
            }
        } else if (json.hasNonNull("exception")) {
            parts.add(json.get("exception").asText());
        } else if (json.hasNonNull("message")) {
            parts.add(json.get("message").asText());
        }
        String message = String.join(" ", parts).replaceAll("<[^>]+>", "").trim();
        String type = json.path("exc_type").asText("");
        return type.isEmpty() || message.isEmpty() ? type + message : type + ": " + message;
    }

    private static JsonNode parse(String text) {
        if (text == null || text.isBlank()) {
            return null;
        }
        try {
            return JSON.readTree(text);
        } catch (IOException e) {
            return null;
        }
    }

    static String write(Object value) {
        try {
            return JSON.writeValueAsString(value);
        } catch (IOException e) {
            throw new IllegalStateException(e);
        }
    }

    private static String segment(String text) {
        return URLEncoder.encode(text, StandardCharsets.UTF_8).replace("+", "%20");
    }
}

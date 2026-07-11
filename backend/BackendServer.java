import com.mongodb.client.MongoClient;
import com.mongodb.client.MongoClients;
import com.mongodb.client.MongoCollection;
import com.mongodb.client.MongoDatabase;
import com.mongodb.client.model.Filters;
import com.mongodb.client.model.UpdateOptions;
import com.mongodb.client.model.Updates;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpHandler;
import com.sun.net.httpserver.HttpServer;
import org.bson.Document;

import java.io.IOException;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;

public class BackendServer {
    private static MongoClient mongoClient;
    private static MongoDatabase database;

    public static void main(String[] args) throws IOException {
        mongoClient = MongoClients.create("mongodb://localhost:27017");
        database = mongoClient.getDatabase("personalization_db");

        seedProducts();

        HttpServer server = HttpServer.create(new InetSocketAddress(8080), 0);
        server.createContext("/api/telemetry", new TelemetryHandler());
        server.createContext("/api/recommendations", new RecommendationsHandler());
        server.setExecutor(null); 
        System.out.println("Server started on port 8080...");
        server.start();
    }

    static class TelemetryHandler implements HttpHandler {
        @Override
        public void handle(HttpExchange exchange) throws IOException {
            enableCors(exchange);
            if ("POST".equalsIgnoreCase(exchange.getRequestMethod())) {
                String body = new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8);
                String userId = extractJsonValue(body, "userId");
                String category = extractJsonValue(body, "category");

                MongoCollection<Document> usersCollection = database.getCollection("users");
                usersCollection.updateOne(
                        Filters.eq("_id", userId),
                        Updates.inc("interactions." + category, 1),
                        new UpdateOptions().upsert(true)
                );

                sendResponse(exchange, 200, "{\"status\": \"Telemetry processed\"}");
            } else {
                sendResponse(exchange, 405, "Method Not Allowed");
            }
        }
    }

    static class RecommendationsHandler implements HttpHandler {
        @Override
        public void handle(HttpExchange exchange) throws IOException {
            enableCors(exchange);
            if ("GET".equalsIgnoreCase(exchange.getRequestMethod())) {
                String query = exchange.getRequestURI().getQuery();
                String userId = query != null ? query.split("=")[1] : "guest";

                MongoCollection<Document> usersCollection = database.getCollection("users");
                Document userProfile = usersCollection.find(Filters.eq("_id", userId)).first();

                String topCategory = "general"; 
                if (userProfile != null && userProfile.containsKey("interactions")) {
                    Document interactions = (Document) userProfile.get("interactions");
                    int maxClicks = -1;
                    for (String category : interactions.keySet()) {
                        int clicks = interactions.getInteger(category);
                        if (clicks > maxClicks) {
                            maxClicks = clicks;
                            topCategory = category;
                        }
                    }
                }

                MongoCollection<Document> productsCollection = database.getCollection("products");
                StringBuilder jsonResponse = new StringBuilder("[");
                for (Document doc : productsCollection.find(Filters.eq("category", topCategory))) {
                    jsonResponse.append(doc.toJson()).append(",");
                }
                if (jsonResponse.length() > 1) jsonResponse.setLength(jsonResponse.length() - 1);
                jsonResponse.append("]");

                sendResponse(exchange, 200, jsonResponse.toString());
            } else {
                sendResponse(exchange, 405, "Method Not Allowed");
            }
        }
    }

    private static void enableCors(HttpExchange exchange) {
        exchange.getResponseHeaders().add("Access-Control-Allow-Origin", "*");
        exchange.getResponseHeaders().add("Access-Control-Allow-Methods", "GET, POST, OPTIONS");
        exchange.getResponseHeaders().add("Access-Control-Allow-Headers", "Content-Type");
    }

    private static void sendResponse(HttpExchange exchange, int statusCode, String response) throws IOException {
        exchange.getResponseHeaders().set("Content-Type", "application/json");
        exchange.sendResponseHeaders(statusCode, response.getBytes(StandardCharsets.UTF_8).length);
        OutputStream os = exchange.getResponseBody();
        os.write(response.getBytes(StandardCharsets.UTF_8));
        os.close();
    }

    private static String extractJsonValue(String json, String key) {
        try {
            int keyIndex = json.indexOf("\"" + key + "\"");
            int colonIndex = json.indexOf(":", keyIndex);
            int startQuote = json.indexOf("\"", colonIndex);
            int endQuote = json.indexOf("\"", startQuote + 1);
            return json.substring(startQuote + 1, endQuote);
        } catch (Exception e) {
            return "unknown";
        }
    }

    private static void seedProducts() {
        MongoCollection<Document> products = database.getCollection("products");
        if (products.countDocuments() == 0) {
            products.insertOne(new Document("name", "Wireless Headphones").append("category", "electronics").append("price", 99.99));
            products.insertOne(new Document("name", "Gaming Mouse").append("category", "electronics").append("price", 49.99));
            products.insertOne(new Document("name", "Running Shoes").append("category", "shoes").append("price", 120.00));
            products.insertOne(new Document("name", "Leather Boots").append("category", "shoes").append("price", 150.00));
            products.insertOne(new Document("name", "Casual Hoodie").append("category", "general").append("price", 39.99));
        }
    }
}

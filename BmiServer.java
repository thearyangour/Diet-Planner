import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;

import java.io.IOException;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;

/**
 * BMI and Diet Planner: Java backend + HTML frontend.
 *
 * The browser page (index.html) sends the user's details to  GET /api/plan
 * and this Java server does all the calculation and returns JSON.
 *
 * Compile: javac BmiServer.java
 * Run:     java BmiServer          (optional port: java BmiServer 9090)
 * Open:    http://localhost:8080
 *
 * Keep index.html in the folder you run the command from (the project root in IntelliJ).
 * Uses only the JDK, so no libraries are needed.
 */
public class BmiServer {

    private static final double[] ACTIVITY = {1.2, 1.375, 1.55, 1.725};

    public static void main(String[] args) throws IOException {
        int port = args.length > 0 ? Integer.parseInt(args[0]) : 8080;
        HttpServer server = HttpServer.create(new InetSocketAddress(port), 0);
        server.createContext("/", BmiServer::servePage);
        server.createContext("/api/plan", BmiServer::servePlan);
        server.start();
        System.out.println("BMI server running. Open http://localhost:" + port + " in your browser.");
        System.out.println("Press the red Stop button (or Ctrl+C) to stop it.");
    }

    // ---------- serves index.html ----------

    private static void servePage(HttpExchange ex) throws IOException {
        String path = ex.getRequestURI().getPath();
        if (!path.equals("/") && !path.equals("/index.html")) {
            send(ex, 404, "text/plain; charset=utf-8", "Not found");
            return;
        }
        Path file = findPage();
        if (file == null) {
            send(ex, 500, "text/plain; charset=utf-8",
                    "index.html not found. Put index.html in this folder: " + Paths.get("").toAbsolutePath());
            return;
        }
        send(ex, 200, "text/html; charset=utf-8", new String(Files.readAllBytes(file), StandardCharsets.UTF_8));
    }

    private static Path findPage() {
        Path[] candidates = {Paths.get("index.html"), Paths.get("src", "index.html"), Paths.get("web", "index.html")};
        for (Path p : candidates) if (Files.isRegularFile(p)) return p;
        return null;
    }

    // ---------- JSON API ----------

    private static void servePlan(HttpExchange ex) throws IOException {
        try {
            Map<String, String> q = parseQuery(ex.getRequestURI().getRawQuery());
            double age = num(q, "age");
            double w = num(q, "weight");
            double h = num(q, "height");
            if (age < 15 || age > 100) throw new IllegalArgumentException("Enter an age between 15 and 100.");
            if (w < 20 || w > 400) throw new IllegalArgumentException("Enter a realistic weight.");
            if (h < 100 || h > 250) throw new IllegalArgumentException("Enter a height between 100 and 250 cm.");
            boolean male = !"f".equals(q.get("sex"));
            boolean veg = !"0".equals(q.get("veg"));
            int activity = (int) Math.max(0, Math.min(3, num(q, "activity")));
            send(ex, 200, "application/json; charset=utf-8", plan(age, male, w, h, activity, q.getOrDefault("goal", "auto"), veg));
        } catch (IllegalArgumentException e) {
            send(ex, 400, "application/json; charset=utf-8", "{\"error\":" + quote(e.getMessage()) + "}");
        }
    }

    /** All the BMI, calorie and diet logic lives here. */
    static String plan(double age, boolean male, double w, double h, int activity, String goalChoice, boolean veg) {
        double m = h / 100.0;
        double bmi = w / (m * m);
        String category = bmi < 18.5 ? "Underweight" : bmi < 25 ? "Healthy weight" : bmi < 30 ? "Overweight" : "Obese";

        String goal = goalChoice;
        if (!goal.equals("lose") && !goal.equals("maintain") && !goal.equals("gain")) {
            goal = bmi < 18.5 ? "gain" : bmi < 25 ? "maintain" : "lose";
        }

        // Mifflin-St Jeor equation
        double bmr = 10 * w + 6.25 * h - 5 * age + (male ? 5 : -161);
        double tdee = bmr * ACTIVITY[activity];
        double target = goal.equals("lose") ? tdee - 500 : goal.equals("gain") ? tdee + 400 : tdee;
        target = Math.max(target, male ? 1500 : 1200);
        long calories = Math.round(target / 10.0) * 10;
        double proteinPerKg = goal.equals("lose") ? 1.6 : goal.equals("gain") ? 1.8 : 1.2;
        long protein = Math.round(w * proteinPerKg);

        double lo = 18.5 * m * m, hi = 24.9 * m * m;
        double change = bmi < 18.5 ? lo - w : bmi >= 25 ? -(w - hi) : 0; // + gain, - lose, 0 in range

        String goalName = goal.equals("lose") ? "Weight loss" : goal.equals("gain") ? "Weight gain" : "Weight maintenance";

        StringBuilder sb = new StringBuilder("{");
        sb.append(String.format(Locale.US, "\"bmi\":%.2f,", bmi));
        sb.append("\"category\":").append(quote(category)).append(',');
        sb.append("\"goal\":").append(quote(goal)).append(',');
        sb.append("\"goalName\":").append(quote(goalName)).append(',');
        sb.append(String.format(Locale.US, "\"healthyLowKg\":%.2f,\"healthyHighKg\":%.2f,\"changeKg\":%.2f,", lo, hi, change));
        sb.append("\"calories\":").append(calories).append(',');
        sb.append("\"protein\":").append(protein).append(',');
        sb.append("\"meals\":").append(array(meals(goal, veg))).append(',');
        sb.append("\"tips\":").append(array(tips(goal)));
        return sb.append('}').toString();
    }

    private static String[] meals(String goal, boolean veg) {
        if (goal.equals("lose")) {
            return veg ? new String[]{
                    "Breakfast|Vegetable poha or 2 besan chillas with mint chutney, tea without sugar",
                    "Lunch|2 rotis, a bowl of dal, a large plate of salad and a small bowl of sabzi",
                    "Snack|Roasted chana or a fruit with a glass of buttermilk",
                    "Dinner|Paneer or tofu bhurji with sauteed vegetables and 1 roti, or moong dal soup"}
                    : new String[]{
                    "Breakfast|2 egg omelette with vegetables and 1 slice of whole wheat toast",
                    "Lunch|Grilled chicken or fish, a bowl of dal, salad and 1 roti or a small portion of rice",
                    "Snack|A boiled egg or roasted chana with green tea",
                    "Dinner|Chicken or egg curry (light on oil) with sauteed vegetables and 1 roti"};
        }
        if (goal.equals("gain")) {
            return veg ? new String[]{
                    "Breakfast|2 stuffed parathas with butter and curd, a banana milkshake with nuts",
                    "Lunch|A big bowl of rice, 2 rotis, dal with ghee, paneer sabzi and curd",
                    "Snack|Peanut butter sandwich or dry fruits with a glass of full-fat milk",
                    "Dinner|Rajma or chole with rice, 2 rotis and a bowl of kheer or a fruit"}
                    : new String[]{
                    "Breakfast|3 egg omelette with 2 toasts and butter, plus a banana shake",
                    "Lunch|A big bowl of rice, 2 rotis, dal, chicken or fish curry and curd",
                    "Snack|Peanut butter sandwich or nuts with a glass of full-fat milk",
                    "Dinner|Chicken or egg curry with rice, 2 rotis and a fruit"};
        }
        return veg ? new String[]{
                "Breakfast|Vegetable upma or 2 parathas with curd and a fruit",
                "Lunch|2-3 rotis or a cup of rice, dal, sabzi, salad and curd",
                "Snack|Handful of nuts and a fruit, or sprouts chaat",
                "Dinner|Paneer or rajma with 2 rotis, vegetables and a salad"}
                : new String[]{
                "Breakfast|2 eggs, whole wheat toast and a fruit",
                "Lunch|Rice or 2-3 rotis, dal, chicken or fish curry, salad and curd",
                "Snack|Handful of nuts and a fruit, or a glass of milk",
                "Dinner|Chicken or egg curry with 2 rotis, vegetables and a salad"};
    }

    private static String[] tips(String goal) {
        if (goal.equals("lose")) return new String[]{
                "Aim for a steady loss of 0.25-0.5 kg per week.",
                "Fill half your plate with vegetables; keep sugary drinks and fried snacks occasional.",
                "Drink water before meals and walk 30 minutes a day."};
        if (goal.equals("gain")) return new String[]{
                "Aim for a gain of 0.25-0.5 kg per week; eat 5-6 times a day if big meals feel heavy.",
                "Add calorie-dense foods such as nuts, ghee, milk, banana and peanut butter.",
                "Do strength training 3 days a week so extra calories build muscle."};
        return new String[]{
                "Keep your weight in the healthy range by matching what you eat to how active you are.",
                "Include protein at every meal and vary your vegetables through the week.",
                "Weigh yourself once a week at the same time of day."};
    }

    // ---------- helpers ----------

    private static Map<String, String> parseQuery(String raw) {
        Map<String, String> map = new HashMap<>();
        if (raw == null) return map;
        for (String pair : raw.split("&")) {
            int i = pair.indexOf('=');
            if (i < 0) continue;
            map.put(URLDecoder.decode(pair.substring(0, i), StandardCharsets.UTF_8),
                    URLDecoder.decode(pair.substring(i + 1), StandardCharsets.UTF_8));
        }
        return map;
    }

    private static double num(Map<String, String> q, String key) {
        try {
            return Double.parseDouble(q.getOrDefault(key, ""));
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException("Please enter a valid number for " + key + ".");
        }
    }

    private static String quote(String s) {
        return "\"" + s.replace("\\", "\\\\").replace("\"", "\\\"") + "\"";
    }

    private static String array(String[] items) {
        StringBuilder sb = new StringBuilder("[");
        for (int i = 0; i < items.length; i++) {
            if (i > 0) sb.append(',');
            sb.append(quote(items[i]));
        }
        return sb.append(']').toString();
    }

    private static void send(HttpExchange ex, int status, String type, String body) throws IOException {
        byte[] bytes = body.getBytes(StandardCharsets.UTF_8);
        ex.getResponseHeaders().set("Content-Type", type);
        ex.getResponseHeaders().set("Cache-Control", "no-store");
        ex.sendResponseHeaders(status, bytes.length);
        try (OutputStream os = ex.getResponseBody()) {
            os.write(bytes);
        }
    }
}

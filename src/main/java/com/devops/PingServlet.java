package com.devops;

import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.io.PrintWriter;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import java.util.concurrent.CopyOnWriteArrayList;

@WebServlet(urlPatterns = {"", "/ping", "/receive", "/messages", "/health"})
public class PingServlet extends HttpServlet {

    private static final long serialVersionUID = 1L;

    private final List<String> inbox = new CopyOnWriteArrayList<>();
    private volatile String lastAction = "No pings sent yet.";
    private final Random random = new Random();
    private final DateTimeFormatter timeFmt = DateTimeFormatter.ofPattern("HH:mm:ss");
    private final HttpClient httpClient = HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(5))
            .build();

    private int serviceId;
    private int totalServices;
    private String myName;
    private String appMode;

    @Override
    public void init() {
        serviceId = Integer.parseInt(System.getenv().getOrDefault("SERVICE_ID", "1"));
        totalServices = Integer.parseInt(System.getenv().getOrDefault("TOTAL_SERVICES", "5"));
        appMode = System.getenv().getOrDefault("APP_MODE", "service");
        myName = "Service " + serviceId;
        System.out.println(">>> [" + myName + "] MicroApplicationsPinger initialized (mode=" + appMode + ")");
    }

    @Override
    protected void doGet(HttpServletRequest req, HttpServletResponse resp) throws IOException {
        String path = req.getServletPath();
        switch (path) {
            case "/health":
                sendText(resp, 500, "OK - MicroApplicationsPinger " + myName + " (Tomcat 10.1) is UP\n");
                break;
            case "/receive":
                handleReceive(req, resp);
                break;
            case "/ping":
                handlePing(req, resp);
                break;
            case "/messages":
                handleMessages(resp);
                break;
            default:
                handleHome(req, resp);
                break;
        }
    }

    @Override
    protected void doPost(HttpServletRequest req, HttpServletResponse resp) throws IOException {
        doGet(req, resp);
    }

    private void handleReceive(HttpServletRequest req, HttpServletResponse resp) throws IOException {
        String from = req.getParameter("from");
        if (from == null || from.isBlank()) {
            from = "Unknown Service";
        }
        String msg = "[" + LocalTime.now().format(timeFmt) + "] " + from + " Pinged you";
        inbox.add(0, msg);
        System.out.println(">>> [" + myName + "] " + msg);

        sendText(resp, 200, myName + " received: " + from + " Pinged you\n");
    }

    private void handlePing(HttpServletRequest req, HttpServletResponse resp) throws IOException {
        String targetParam = req.getParameter("target");
        targetParam = (targetParam == null) ? "" : targetParam.trim();
        boolean fromUi = "1".equals(req.getParameter("ui"));

        int targetId;
        if ("random".equalsIgnoreCase(targetParam)) {
            List<Integer> others = new ArrayList<>();
            for (int i = 1; i <= totalServices; i++) {
                if (i != serviceId) {
                    others.add(i);
                }
            }
            targetId = others.get(random.nextInt(others.size()));
        } else {
            try {
                targetId = Integer.parseInt(targetParam);
            } catch (NumberFormatException e) {
                sendText(resp, 400, "Invalid target. Use ?target=2 or ?target=random\n");
                return;
            }
        }

        if (targetId < 1 || targetId > totalServices || targetId == serviceId) {
            sendText(resp, 400, "Choose another service (1-" + totalServices
                    + ", not " + serviceId + ") or random.\n");
            return;
        }

        // Custom Docker bridge DNS resolves 'service1'..'service5' on internal port 8080
        String targetContainer = "service" + targetId;
        String encodedFrom = URLEncoder.encode(myName, StandardCharsets.UTF_8);
        String targetUrl = "http://" + targetContainer + ":8080/receive?from=" + encodedFrom;

        String result;
        try {
            HttpRequest request = HttpRequest.newBuilder()
                    .uri(URI.create(targetUrl))
                    .timeout(Duration.ofSeconds(5))
                    .GET()
                    .build();
            HttpResponse<String> response =
                    httpClient.send(request, HttpResponse.BodyHandlers.ofString());
            result = myName + " -> Service " + targetId + " (" + targetContainer
                    + ":8080) | Reply: " + response.body().trim();
        } catch (Exception e) {
            if (e instanceof InterruptedException) {
                Thread.currentThread().interrupt();
            }
            result = "FAILED to ping " + targetContainer + ": " + e.getMessage();
        }

        lastAction = result;
        System.out.println(">>> [" + myName + "] " + result);

        if (fromUi) {
            resp.sendRedirect("/");
        } else {
            sendText(resp, 200, result + "\n");
        }
    }

    private void handleMessages(HttpServletResponse resp) throws IOException {
        if (inbox.isEmpty()) {
            sendText(resp, 200, myName + " Inbox: (no pings yet)\n");
        } else {
            sendText(resp, 200, myName + " Inbox:\n" + String.join("\n", inbox) + "\n");
        }
    }

    private void handleHome(HttpServletRequest req, HttpServletResponse resp) throws IOException {
        if ("status".equalsIgnoreCase(appMode)) {
            resp.sendRedirect("/status");
            return;
        }

        String host = escapeHtml(req.getServerName());
        resp.setStatus(200);
        resp.setContentType("text/html; charset=UTF-8");
        PrintWriter out = resp.getWriter();

        out.println("<!DOCTYPE html><html><head><title>MicroApplicationsPinger - " + myName + "</title>");
        out.println("<style>body{font-family:Arial,sans-serif;max-width:720px;margin:30px auto;padding:0 16px;}");
        out.println(".badge{display:inline-block;background:#e8f0fe;color:#1967d2;padding:4px 10px;border-radius:12px;font-size:13px;}");
        out.println(".btn{display:inline-block;padding:10px 16px;margin:6px 6px 6px 0;background:#1a73e8;color:#fff;text-decoration:none;border-radius:6px;font-weight:bold;}");
        out.println(".rand{background:#d93025;}.refresh{background:#188038;}.status{background:#5f6368;}");
        out.println(".box{background:#f1f3f4;padding:12px;border-radius:6px;margin:14px 0;}</style></head><body>");
        out.println("<h1>MicroApplicationsPinger: " + myName + "</h1>");
        out.println("<p><span class='badge'>Apache Tomcat 10.1</span> <span class='badge'>Container: service"
                + serviceId + "</span> <span class='badge'>Bridge: microapp-net</span> "
                + "<a class='btn status' href='http://" + host + ":9090/status'>Container Status (9090)</a></p>");
        out.println("<h3>Ping Another Micro Application:</h3><div>");

        for (int i = 1; i <= totalServices; i++) {
            if (i != serviceId) {
                out.println("<a class='btn' href='/ping?target=" + i + "&ui=1'>Ping Service " + i + "</a>");
            }
        }
        out.println("<a class='btn rand' href='/ping?target=random&ui=1'>Ping Random</a></div>");
        out.println("<div class='box'><strong>Last Sent:</strong> " + escapeHtml(lastAction) + "</div>");
        out.println("<h3>Received Pings Inbox <a class='btn refresh' href='/'>Refresh</a></h3>");

        if (inbox.isEmpty()) {
            out.println("<p>No pings received yet.</p>");
        } else {
            out.println("<ul>");
            for (String msg : inbox) {
                out.println("<li><strong>" + escapeHtml(msg) + "</strong></li>");
            }
            out.println("</ul>");
        }
        out.println("</body></html>");
    }

    private void sendText(HttpServletResponse resp, int status, String body) throws IOException {
        resp.setStatus(status);
        resp.setContentType("text/plain; charset=UTF-8");
        resp.getWriter().print(body);
    }

    private String escapeHtml(String s) {
        return s.replace("&", "&amp;")
                .replace("<", "&lt;")
                .replace(">", "&gt;")
                .replace("\"", "&quot;");
    }
}   
package com.devops;

import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.io.PrintWriter;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;

@WebServlet(urlPatterns = {"/status", "/status-text"})
public class StatusServlet extends HttpServlet {

    private static final long serialVersionUID = 1L;
    private final HttpClient httpClient = HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(2))
            .build();

    private int totalServices;

    @Override
    public void init() {
        totalServices = Integer.parseInt(System.getenv().getOrDefault("TOTAL_SERVICES", "5"));
    }

    @Override
    protected void doGet(HttpServletRequest req, HttpServletResponse resp) throws IOException {
        if ("/status-text".equals(req.getServletPath())) {
            handleTextStatus(resp);
        } else {
            handleHtmlStatus(req, resp);
        }
    }

    private void handleTextStatus(HttpServletResponse resp) throws IOException {
        resp.setStatus(200);
        resp.setContentType("text/plain; charset=UTF-8");
        PrintWriter out = resp.getWriter();
        out.println("=== MicroApplicationsPinger Container Status (Bridge: microapp-net) ===");
        for (int i = 1; i <= totalServices; i++) {
            ServiceInfo info = checkService(i);
            int port = 9090 + i;
            out.println("service" + i + " (port " + port + "): "
                    + (info.up ? "UP" : "DOWN") + " | " + info.latestPing);
        }
    }

    private void handleHtmlStatus(HttpServletRequest req, HttpServletResponse resp) throws IOException {
        String host = escapeHtml(req.getServerName());
        resp.setStatus(200);
        resp.setContentType("text/html; charset=UTF-8");
        PrintWriter out = resp.getWriter();

        out.println("<!DOCTYPE html><html><head><title>MicroApplicationsPinger - Container Status</title>");
        out.println("<style>body{font-family:Arial,sans-serif;max-width:860px;margin:30px auto;padding:0 16px;}");
        out.println("table{width:100%;border-collapse:collapse;margin-top:16px;}");
        out.println("th,td{border:1px solid #dadce0;padding:10px 12px;text-align:left;}");
        out.println("th{background:#f1f3f4;}");
        out.println(".up{background:#e6f4ea;color:#137333;padding:4px 10px;border-radius:12px;font-weight:bold;}");
        out.println(".down{background:#fce8e6;color:#c5221f;padding:4px 10px;border-radius:12px;font-weight:bold;}");
        out.println(".btn{display:inline-block;padding:6px 12px;background:#1a73e8;color:#fff;text-decoration:none;border-radius:5px;font-size:13px;font-weight:bold;}");
        out.println(".refresh{background:#188038;padding:10px 16px;font-size:14px;}</style></head><body>");
        out.println("<h1>MicroApplicationsPinger — Container Status Dashboard</h1>");
        out.println("<p>Checking all 5 Tomcat containers live over Docker bridge network <strong>microapp-net</strong>. "
                + "<a class='btn refresh' href='/status'>Refresh Status</a></p>");
        out.println("<table><tr><th>Micro App</th><th>Container</th><th>Host Port</th><th>Status</th><th>Latest Received Ping</th><th>Open</th></tr>");

        for (int i = 1; i <= totalServices; i++) {
            ServiceInfo info = checkService(i);
            int port = 9090 + i;
            String badge = info.up ? "<span class='up'>UP</span>" : "<span class='down'>DOWN</span>";
            out.println("<tr>");
            out.println("<td><strong>Service " + i + "</strong></td>");
            out.println("<td><code>service" + i + ":8080</code></td>");
            out.println("<td>" + port + "</td>");
            out.println("<td>" + badge + "</td>");
            out.println("<td>" + escapeHtml(info.latestPing) + "</td>");
            out.println("<td><a class='btn' target='_blank' href='http://" + host + ":" + port + "/'>Open :" + port + "</a></td>");
            out.println("</tr>");
        }

        out.println("</table></body></html>");
    }

    private ServiceInfo checkService(int id) {
        String container = "service" + id;
        try {
            HttpRequest healthReq = HttpRequest.newBuilder()
                    .uri(URI.create("http://" + container + ":8080/health"))
                    .timeout(Duration.ofSeconds(2))
                    .GET()
                    .build();
            HttpResponse<String> healthResp =
                    httpClient.send(healthReq, HttpResponse.BodyHandlers.ofString());

            if (healthResp.statusCode() != 200) {
                return new ServiceInfo(false, "HTTP " + healthResp.statusCode());
            }

            HttpRequest msgReq = HttpRequest.newBuilder()
                    .uri(URI.create("http://" + container + ":8080/messages"))
                    .timeout(Duration.ofSeconds(2))
                    .GET()
                    .build();
            HttpResponse<String> msgResp =
                    httpClient.send(msgReq, HttpResponse.BodyHandlers.ofString());
            String[] lines = msgResp.body().trim().split("\\R");
            String latest = (lines.length >= 2) ? lines[1] : "(no pings yet)";
            return new ServiceInfo(true, latest);
        } catch (Exception e) {
            if (e instanceof InterruptedException) {
                Thread.currentThread().interrupt();
            }
            return new ServiceInfo(false, "Container stopped / unreachable");
        }
    }

    private String escapeHtml(String s) {
        return s.replace("&", "&amp;")
                .replace("<", "&lt;")
                .replace(">", "&gt;")
                .replace("\"", "&quot;");
    }

    private static class ServiceInfo {
        final boolean up;
        final String latestPing;

        ServiceInfo(boolean up, String latestPing) {
            this.up = up;
            this.latestPing = latestPing;
        }
    }
}
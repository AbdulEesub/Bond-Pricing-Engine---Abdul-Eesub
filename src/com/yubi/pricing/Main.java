package com.yubi.pricing;

import com.sun.net.httpserver.HttpServer;
import com.yubi.pricing.engine.BondPricingEngine;
import com.yubi.pricing.engine.MarketMakerAgent;
import com.yubi.pricing.model.*;
import java.io.InputStream;
import java.io.OutputStream;
import java.math.BigDecimal;
import java.net.InetSocketAddress;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import java.util.*;

public class Main {
    public static void main(String[] args) throws Exception {
        BondPricingEngine engine = new BondPricingEngine();
        MarketMakerAgent mmAgent = new MarketMakerAgent();

        NavigableMap<Double, BigDecimal> curveMap = new TreeMap<>();
        curveMap.put(0.25, new BigDecimal("0.0640"));
        curveMap.put(1.00, new BigDecimal("0.0665"));
        curveMap.put(3.00, new BigDecimal("0.0695"));
        curveMap.put(5.00, new BigDecimal("0.0715"));
        curveMap.put(10.00, new BigDecimal("0.0735"));
        MarketCurve curve = new MarketCurve(curveMap);

        BondTermSheet sampleBond = new BondTermSheet(
            "INE001A07SW3",
            new BigDecimal("1000.00"),
            new BigDecimal("0.0750"),
            2,
            LocalDate.of(2024, 1, 15),
            LocalDate.of(2029, 1, 15),
            DayCountConvention.ACT_365F,
            BusinessDayConvention.MODIFIED_FOLLOWING,
            false,
            new BigDecimal("1.80")
        );

        LocalDate settle = LocalDate.of(2026, 12, 6);
        PricingResult res = engine.price(sampleBond, curve, settle, null);
        MarketMakerAgent.Quote quote = mmAgent.quoteTwoWay(res, 0.15, 0.012);

        System.out.println("=== YUBI HIGH-PRECISION BOND PRICING ENGINE ===");
        System.out.printf("ISIN: %s | Clean: %s | Dirty: %s | Accrued: %s%n",
            res.isin(), res.cleanPrice(), res.dirtyPrice(), res.accruedInterest());
        System.out.printf("YTM: %s | ModDur: %s | Convexity: %s | DV01: %s%n",
            res.yieldToMaturity(), res.modifiedDuration(), res.convexity(), res.dv01());
        System.out.printf("Price Elasticity (Ed): %s | Projected Demand Shift: %s%%%n",
            res.priceElasticityOfDemand(), res.projectedDemandShiftPct());
        System.out.printf("MM Quote -> Bid: %s | Ask: %s | Spread: %s bps%n",
            quote.bidPrice(), quote.askPrice(), quote.spreadBps());

        int iterations = 50_000;
        long[] latencies = new long[iterations];
        long benchStart = System.nanoTime();
        for (int i = 0; i < iterations; i++) {
            long t0 = System.nanoTime();
            engine.price(sampleBond, curve, settle, null);
            latencies[i] = System.nanoTime() - t0;
        }
        long totalNs = System.nanoTime() - benchStart;
        Arrays.sort(latencies);
        double throughput = iterations / (totalNs / 1_000_000_000.0);
        System.out.printf("Benchmark (%d bonds): %,.0f bonds/sec | p50: %.2f us | p99: %.2f us%n",
            iterations, throughput, latencies[iterations / 2] / 1000.0, latencies[(int)(iterations * 0.99)] / 1000.0);

        String envPort = System.getenv("PORT");
        if (Arrays.asList(args).contains("--server") || envPort != null) {
            int port = (envPort != null) ? Integer.parseInt(envPort) : 8080;
            startServer(engine, mmAgent, port);
        }
    }

    private static void startServer(BondPricingEngine engine, MarketMakerAgent mmAgent, int port) throws Exception {
        HttpServer server = HttpServer.create(new InetSocketAddress("0.0.0.0", port), 0);
        server.createContext("/", exchange -> {
            byte[] html = loadHtmlBytes();
            exchange.getResponseHeaders().set("Content-Type", "text/html; charset=UTF-8");
            exchange.getResponseHeaders().set("Cache-Control", "no-store, no-cache, must-revalidate");
            exchange.sendResponseHeaders(200, html.length);
            try (OutputStream os = exchange.getResponseBody()) {
                os.write(html);
            }
        });
        server.createContext("/api/price", exchange -> {
            try {
                String query = exchange.getRequestURI().getRawQuery();
                Map<String, String> params = parseQuery(query);
                double coupon = parseDoubleOrDefault(params.get("coupon"), 0.075);
                double alpha = parseDoubleOrDefault(params.get("alpha"), 1.8);
                double curveShift = parseDoubleOrDefault(params.get("shift"), 0.0);
                DayCountConvention dc = parseDayCountOrDefault(params.get("dc"), DayCountConvention.ACT_365F);

                NavigableMap<Double, BigDecimal> m = new TreeMap<>();
                m.put(0.25, BigDecimal.valueOf(0.064 + curveShift));
                m.put(1.00, BigDecimal.valueOf(0.0665 + curveShift));
                m.put(3.00, BigDecimal.valueOf(0.0695 + curveShift));
                m.put(5.00, BigDecimal.valueOf(0.0715 + curveShift));
                m.put(10.00, BigDecimal.valueOf(0.0735 + curveShift));

                BondTermSheet bond = new BondTermSheet(
                    "CUSTOM-BOND",
                    new BigDecimal("1000"),
                    BigDecimal.valueOf(coupon),
                    2,
                    LocalDate.of(2024, 1, 15),
                    LocalDate.of(2029, 1, 15),
                    dc,
                    BusinessDayConvention.MODIFIED_FOLLOWING,
                    false,
                    BigDecimal.valueOf(alpha)
                );
                PricingResult r = engine.price(bond, new MarketCurve(m), LocalDate.of(2026, 12, 6), null);
                MarketMakerAgent.Quote q = mmAgent.quoteTwoWay(r, 0.0, 0.01);

                String json = String.format(
                    Locale.US,
                    "{\"clean\":%s,\"dirty\":%s,\"accrued\":%s,\"ytm\":%s,\"modDur\":%s,\"convexity\":%s,\"dv01\":%s,\"ped\":%s,\"demandShift\":%s,\"bid\":%s,\"ask\":%s}",
                    r.cleanPrice(), r.dirtyPrice(), r.accruedInterest(), r.yieldToMaturity(),
                    r.modifiedDuration(), r.convexity(), r.dv01(), r.priceElasticityOfDemand(),
                    r.projectedDemandShiftPct(), q.bidPrice(), q.askPrice()
                );
                byte[] bytes = json.getBytes(StandardCharsets.UTF_8);
                exchange.getResponseHeaders().set("Content-Type", "application/json; charset=UTF-8");
                exchange.getResponseHeaders().set("Cache-Control", "no-store, no-cache, must-revalidate");
                exchange.sendResponseHeaders(200, bytes.length);
                try (OutputStream os = exchange.getResponseBody()) {
                    os.write(bytes);
                }
            } catch (Exception ex) {
                String msg = ex.getMessage() == null ? "Bad request" : ex.getMessage().replace("\"", "'");
                byte[] errBytes = ("{\"error\":\"" + msg + "\"}").getBytes(StandardCharsets.UTF_8);
                exchange.getResponseHeaders().set("Content-Type", "application/json; charset=UTF-8");
                exchange.sendResponseHeaders(400, errBytes.length);
                try (OutputStream os = exchange.getResponseBody()) {
                    os.write(errBytes);
                }
            }
        });
        server.start();
        System.out.println("Interactive Terminal live on port " + port);
    }

    private static byte[] loadHtmlBytes() {
        try {
            Path p1 = Path.of("src/resources/index.html");
            if (Files.exists(p1)) {
                return Files.readAllBytes(p1);
            }
            try (InputStream is = Main.class.getResourceAsStream("/index.html")) {
                if (is != null) {
                    return is.readAllBytes();
                }
            }
        } catch (Exception ignored) {}
        return "<html><body>Bond Pricing Lab</body></html>".getBytes(StandardCharsets.UTF_8);
    }

    private static double parseDoubleOrDefault(String raw, double def) {
        if (raw == null || raw.isBlank()) return def;
        try {
            double v = Double.parseDouble(raw.trim());
            return Double.isFinite(v) ? v : def;
        } catch (NumberFormatException e) {
            return def;
        }
    }

    private static DayCountConvention parseDayCountOrDefault(String raw, DayCountConvention def) {
        if (raw == null || raw.isBlank()) return def;
        try {
            return DayCountConvention.valueOf(raw.trim());
        } catch (IllegalArgumentException e) {
            return def;
        }
    }

    private static Map<String, String> parseQuery(String q) {
        Map<String, String> map = new HashMap<>();
        if (q == null || q.isBlank()) return map;
        for (String pair : q.split("&")) {
            int idx = pair.indexOf('=');
            if (idx > 0) {
                String k = URLDecoder.decode(pair.substring(0, idx), StandardCharsets.UTF_8);
                String v = URLDecoder.decode(pair.substring(idx + 1), StandardCharsets.UTF_8);
                map.put(k, v);
            }
        }
        return map;
    }
}
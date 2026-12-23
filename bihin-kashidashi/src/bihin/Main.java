package bihin;

import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.net.URLDecoder;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.HashMap;
import java.util.Map;

/**
 * 備品貸出帳の起動クラス。
 * Java標準の HttpServer だけで動かしている（外部のライブラリは使っていない）。
 *
 * 起動したら、ブラウザで http://localhost:8080/ を開く。
 */
public class Main {

    private static LendingService service;

    public static void main(String[] args) throws IOException {
        int port = args.length > 0 ? Integer.parseInt(args[0]) : 8080;
        service = new LendingService(new CsvStore(Path.of("data")));

        HttpServer server = HttpServer.create(new InetSocketAddress(port), 0);
        server.createContext("/", Main::route);
        server.start();
        System.out.println("備品貸出帳を起動しました： http://localhost:" + port + "/");
    }

    private static void route(HttpExchange ex) throws IOException {
        String path = ex.getRequestURI().getPath();
        String method = ex.getRequestMethod();
        try {
            if (path.equals("/") && method.equals("GET")) {
                Map<String, String> q = parse(ex.getRequestURI().getRawQuery());
                html(ex, Pages.list(service.allItems(), q.get("msg")));

            } else if (path.equals("/lend") && method.equals("GET")) {
                String code = parse(ex.getRequestURI().getRawQuery()).get("code");
                var item = service.find(code);
                if (item.isEmpty()) {
                    redirect(ex, "/");
                } else {
                    html(ex, Pages.lendForm(item.get(), null, null, null, null));
                }

            } else if (path.equals("/lend") && method.equals("POST")) {
                lend(ex);

            } else if (path.equals("/return") && method.equals("POST")) {
                String code = readForm(ex).get("code");
                var item = service.find(code);
                service.giveBack(code);
                String msg = item.map(it -> it.name() + "（" + it.code() + "）の返却を受け付けました。").orElse("");
                redirect(ex, "/?msg=" + enc(msg));

            } else if (path.equals("/history") && method.equals("GET")) {
                html(ex, Pages.history(service.history()));

            } else if (path.equals("/items/new") && method.equals("GET")) {
                html(ex, Pages.newItemForm(null, null, null, null));

            } else if (path.equals("/items/new") && method.equals("POST")) {
                addItem(ex);

            } else if (path.equals("/static/style.css")) {
                Path css = Path.of("static", "style.css");
                send(ex, 200, "text/css; charset=UTF-8", Files.readAllBytes(css));

            } else {
                send(ex, 404, "text/plain; charset=UTF-8", "ページが見つかりません。".getBytes(StandardCharsets.UTF_8));
            }
        } catch (Exception e) {
            e.printStackTrace();
            send(ex, 500, "text/plain; charset=UTF-8",
                    "うまく処理できませんでした。もう一度試してください。".getBytes(StandardCharsets.UTF_8));
        }
    }

    private static void lend(HttpExchange ex) throws IOException {
        Map<String, String> f = readForm(ex);
        String code = f.get("code");
        String person = f.getOrDefault("person", "").strip();
        String dept = f.getOrDefault("dept", "").strip();
        String dueText = f.getOrDefault("due", "");
        var item = service.find(code);
        if (item.isEmpty()) {
            redirect(ex, "/");
            return;
        }
        try {
            if (person.isEmpty()) {
                throw new IllegalArgumentException("借りる人の名前を入れてください。");
            }
            LocalDate due = LocalDate.parse(dueText);
            service.lend(code, person, dept, due);
            String msg = item.get().name() + "（" + code + "）を" + person + "さんに貸し出しました。";
            redirect(ex, "/?msg=" + enc(msg));
        } catch (DateTimeParseException e) {
            html(ex, Pages.lendForm(item.get(), "返却予定日を選んでください。", person, dept, dueText));
        } catch (IllegalArgumentException | IllegalStateException e) {
            html(ex, Pages.lendForm(item.get(), e.getMessage(), person, dept, dueText));
        }
    }

    private static void addItem(HttpExchange ex) throws IOException {
        Map<String, String> f = readForm(ex);
        String code = f.getOrDefault("code", "").strip().toUpperCase();
        String name = f.getOrDefault("name", "").strip();
        String place = f.getOrDefault("place", "").strip();
        try {
            if (code.isEmpty() || name.isEmpty()) {
                throw new IllegalArgumentException("管理番号と品名を入れてください。");
            }
            service.addItem(code, name, place);
            redirect(ex, "/?msg=" + enc(name + "（" + code + "）を登録しました。"));
        } catch (IllegalArgumentException e) {
            html(ex, Pages.newItemForm(e.getMessage(), code, name, place));
        }
    }

    // ---------- 送受信の小さな道具 ----------

    private static Map<String, String> readForm(HttpExchange ex) throws IOException {
        try (InputStream in = ex.getRequestBody()) {
            return parse(new String(in.readAllBytes(), StandardCharsets.UTF_8));
        }
    }

    private static Map<String, String> parse(String raw) {
        Map<String, String> map = new HashMap<>();
        if (raw == null || raw.isEmpty()) return map;
        for (String pair : raw.split("&")) {
            int i = pair.indexOf('=');
            if (i < 0) continue;
            map.put(URLDecoder.decode(pair.substring(0, i), StandardCharsets.UTF_8),
                    URLDecoder.decode(pair.substring(i + 1), StandardCharsets.UTF_8));
        }
        return map;
    }

    private static String enc(String s) {
        return URLEncoder.encode(s, StandardCharsets.UTF_8);
    }

    private static void html(HttpExchange ex, String body) throws IOException {
        send(ex, 200, "text/html; charset=UTF-8", body.getBytes(StandardCharsets.UTF_8));
    }

    /** 送信のあとは一覧などへ移す（再読み込みで二重に登録されないように） */
    private static void redirect(HttpExchange ex, String location) throws IOException {
        ex.getResponseHeaders().set("Location", location);
        ex.sendResponseHeaders(303, -1);
        ex.close();
    }

    private static void send(HttpExchange ex, int status, String type, byte[] bytes) throws IOException {
        ex.getResponseHeaders().set("Content-Type", type);
        ex.sendResponseHeaders(status, bytes.length);
        try (OutputStream out = ex.getResponseBody()) {
            out.write(bytes);
        }
    }
}

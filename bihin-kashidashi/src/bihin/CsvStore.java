package bihin;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/**
 * 備品と履歴をCSVファイルに保存する。
 * Excelでも開けるように、1行目に見出しを入れておく。
 */
public class CsvStore {

    /** WindowsのExcelで開いたときに文字化けしないよう、ファイルの先頭に付ける印（BOM） */
    private static final String BOM = "\uFEFF";

    private final Path itemsFile;
    private final Path historyFile;

    public CsvStore(Path dataDir) throws IOException {
        Files.createDirectories(dataDir);
        this.itemsFile = dataDir.resolve("items.csv");
        this.historyFile = dataDir.resolve("history.csv");
    }

    public boolean hasItems() {
        return Files.exists(itemsFile);
    }

    // ---------- 備品 ----------

    public List<Item> loadItems() throws IOException {
        List<Item> items = new ArrayList<>();
        if (!Files.exists(itemsFile)) {
            return items;
        }
        List<String> lines = Files.readAllLines(itemsFile, StandardCharsets.UTF_8);
        for (int i = 1; i < lines.size(); i++) {           // 1行目は見出し
            if (lines.get(i).isBlank()) continue;
            List<String> c = parseLine(lines.get(i));
            items.add(new Item(c.get(0), c.get(1), c.get(2), c.get(3), c.get(4),
                    toDate(c.get(5)), toDate(c.get(6))));
        }
        return items;
    }

    public void saveItems(List<Item> items) throws IOException {
        List<String> lines = new ArrayList<>();
        lines.add(BOM + "管理番号,品名,保管場所,借りている人,部署,貸出日,返却予定日");
        for (Item it : items) {
            lines.add(String.join(",",
                    quote(it.code()), quote(it.name()), quote(it.place()),
                    quote(it.borrower()), quote(it.dept()),
                    quote(str(it.lentOn())), quote(str(it.dueOn()))));
        }
        Files.write(itemsFile, lines, StandardCharsets.UTF_8);
    }

    // ---------- 履歴 ----------

    public List<HistoryEntry> loadHistory() throws IOException {
        List<HistoryEntry> list = new ArrayList<>();
        if (!Files.exists(historyFile)) {
            return list;
        }
        List<String> lines = Files.readAllLines(historyFile, StandardCharsets.UTF_8);
        for (int i = 1; i < lines.size(); i++) {
            if (lines.get(i).isBlank()) continue;
            List<String> c = parseLine(lines.get(i));
            list.add(new HistoryEntry(LocalDateTime.parse(c.get(0)), c.get(1), c.get(2), c.get(3), c.get(4)));
        }
        return list;
    }

    public void appendHistory(HistoryEntry e) throws IOException {
        if (!Files.exists(historyFile)) {
            Files.writeString(historyFile, BOM + "日時,内容,管理番号,品名,借りた人\n", StandardCharsets.UTF_8);
        }
        String line = String.join(",",
                quote(e.at().withNano(0).toString()), quote(e.action()), quote(e.code()),
                quote(e.itemName()), quote(e.person())) + "\n";
        Files.writeString(historyFile, line, StandardCharsets.UTF_8, java.nio.file.StandardOpenOption.APPEND);
    }

    // ---------- CSVの読み書き ----------

    /** 値にカンマや " が入っていても崩れないように " で囲む */
    private static String quote(String s) {
        if (s == null) s = "";
        return "\"" + s.replace("\"", "\"\"") + "\"";
    }

    private static List<String> parseLine(String line) {
        List<String> cells = new ArrayList<>();
        StringBuilder cur = new StringBuilder();
        boolean inQuote = false;
        for (int i = 0; i < line.length(); i++) {
            char ch = line.charAt(i);
            if (inQuote) {
                if (ch == '"' && i + 1 < line.length() && line.charAt(i + 1) == '"') {
                    cur.append('"');
                    i++;
                } else if (ch == '"') {
                    inQuote = false;
                } else {
                    cur.append(ch);
                }
            } else if (ch == '"') {
                inQuote = true;
            } else if (ch == ',') {
                cells.add(cur.toString());
                cur.setLength(0);
            } else {
                cur.append(ch);
            }
        }
        cells.add(cur.toString());
        while (cells.size() < 7) cells.add("");
        return cells;
    }

    private static LocalDate toDate(String s) {
        return (s == null || s.isBlank()) ? null : LocalDate.parse(s);
    }

    private static String str(LocalDate d) {
        return d == null ? "" : d.toString();
    }
}

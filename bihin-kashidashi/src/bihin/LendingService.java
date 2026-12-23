package bihin;

import java.io.IOException;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;

/**
 * 貸し出し・返却・備品の登録をまとめて受け持つ。
 * 画面からの操作は必ずここを通し、変更のたびにCSVへ書き戻す。
 */
public class LendingService {

    private final CsvStore store;
    private final List<Item> items;

    public LendingService(CsvStore store) throws IOException {
        this.store = store;
        if (!store.hasItems()) {
            store.saveItems(sampleItems(LocalDate.now()));
        }
        this.items = new ArrayList<>(store.loadItems());
    }

    public synchronized List<Item> allItems() {
        List<Item> copy = new ArrayList<>(items);
        copy.sort(Comparator.comparing(Item::code));
        return copy;
    }

    public synchronized Optional<Item> find(String code) {
        return items.stream().filter(it -> it.code().equals(code)).findFirst();
    }

    public synchronized void lend(String code, String person, String dept, LocalDate due) throws IOException {
        Item item = find(code).orElseThrow(() -> new IllegalArgumentException("その管理番号の備品はありません。"));
        if (item.isLent()) {
            throw new IllegalStateException(item.name() + "は、" + item.borrower() + "さんに貸し出し中です。");
        }
        LocalDate today = LocalDate.now();
        if (due.isBefore(today)) {
            throw new IllegalArgumentException("返却予定日は、今日以降の日付にしてください。");
        }
        replace(item.lendTo(person, dept, today, due));
        store.appendHistory(new HistoryEntry(LocalDateTime.now(), "貸出", code, item.name(), person));
    }

    public synchronized void giveBack(String code) throws IOException {
        Item item = find(code).orElseThrow(() -> new IllegalArgumentException("その管理番号の備品はありません。"));
        if (!item.isLent()) {
            return; // 二重に押されたときは何もしない
        }
        replace(item.returned());
        store.appendHistory(new HistoryEntry(LocalDateTime.now(), "返却", code, item.name(), item.borrower()));
    }

    public synchronized void addItem(String code, String name, String place) throws IOException {
        if (find(code).isPresent()) {
            throw new IllegalArgumentException("管理番号「" + code + "」は、もう使われています。");
        }
        items.add(new Item(code, name, place, "", "", null, null));
        store.saveItems(items);
        store.appendHistory(new HistoryEntry(LocalDateTime.now(), "登録", code, name, ""));
    }

    public List<HistoryEntry> history() throws IOException {
        List<HistoryEntry> list = store.loadHistory();
        Collections.reverse(list); // 新しい順
        return list;
    }

    private void replace(Item updated) throws IOException {
        for (int i = 0; i < items.size(); i++) {
            if (items.get(i).code().equals(updated.code())) {
                items.set(i, updated);
            }
        }
        store.saveItems(items);
    }

    /** 初めて起動したときに入れておく見本のデータ */
    private static List<Item> sampleItems(LocalDate today) {
        List<Item> list = new ArrayList<>();
        list.add(new Item("PC-01", "ノートPC（14インチ）", "総務部 棚A", "", "", null, null));
        list.add(new Item("PC-02", "ノートPC（14インチ）", "総務部 棚A", "山本", "営業部", today.minusDays(4), today.plusDays(3)));
        list.add(new Item("PC-03", "ノートPC（13インチ・軽量）", "総務部 棚A", "", "", null, null));
        list.add(new Item("PJ-01", "プロジェクター", "第2会議室", "", "", null, null));
        list.add(new Item("WF-01", "モバイルWi-Fiルーター", "総務部 棚B", "佐々木", "営業部", today.minusDays(9), today.minusDays(2)));
        list.add(new Item("CM-01", "デジタルカメラ", "総務部 棚B", "中村", "製造部", today.minusDays(1), today.plusDays(5)));
        list.add(new Item("TB-01", "タブレット（展示会用）", "総務部 棚B", "", "", null, null));
        list.add(new Item("MC-01", "ワイヤレスマイク", "第2会議室", "", "", null, null));
        return list;
    }
}

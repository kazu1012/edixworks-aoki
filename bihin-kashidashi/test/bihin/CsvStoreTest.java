package bihin;

import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import java.util.List;

/**
 * CSVの保存と読み込みが崩れないかを確かめる。
 * 名前にカンマや " が入っていても、元どおりに読めることを見ている。
 */
public class CsvStoreTest {

    public static void main(String[] args) throws Exception {
        Path dir = Files.createTempDirectory("bihin-test");
        CsvStore store = new CsvStore(dir);

        Item item = new Item("PC-09", "ノートPC, 予備", "棚\"A\"", "山田", "総務部",
                LocalDate.of(2026, 12, 1), LocalDate.of(2026, 12, 8));
        store.saveItems(List.of(item));
        Item loaded = store.loadItems().get(0);

        check(loaded.equals(item), "カンマと \" を含む値を、そのまま読み戻せる");
        check(loaded.isOverdue(LocalDate.of(2026, 12, 9)), "返却予定日の翌日は期限切れになる");
        check(!loaded.isOverdue(LocalDate.of(2026, 12, 8)), "返却予定日の当日は期限切れにならない");
        check(!loaded.returned().isLent(), "返却すると貸出中ではなくなる");

        System.out.println("すべて通りました。");
    }

    private static void check(boolean ok, String what) {
        if (!ok) {
            throw new AssertionError("失敗：" + what);
        }
        System.out.println("OK：" + what);
    }
}

package bihin;

import java.time.LocalDate;

/**
 * 備品1点分の情報。貸し出していないときは borrower 以下が空になる。
 */
public record Item(
        String code,        // 管理番号（例：PC-01）
        String name,        // 品名
        String place,       // 保管場所
        String borrower,    // 借りている人
        String dept,        // 借りている人の部署
        LocalDate lentOn,   // 貸出日
        LocalDate dueOn) {  // 返却予定日

    public boolean isLent() {
        return borrower != null && !borrower.isBlank();
    }

    public boolean isOverdue(LocalDate today) {
        return isLent() && dueOn != null && dueOn.isBefore(today);
    }

    public Item lendTo(String person, String department, LocalDate today, LocalDate due) {
        return new Item(code, name, place, person, department, today, due);
    }

    public Item returned() {
        return new Item(code, name, place, "", "", null, null);
    }
}

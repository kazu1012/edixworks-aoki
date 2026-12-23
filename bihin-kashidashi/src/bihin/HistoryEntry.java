package bihin;

import java.time.LocalDateTime;

/**
 * 貸出・返却・登録の記録1行分。
 */
public record HistoryEntry(
        LocalDateTime at,
        String action,      // 貸出 / 返却 / 登録
        String code,
        String itemName,
        String person) {
}

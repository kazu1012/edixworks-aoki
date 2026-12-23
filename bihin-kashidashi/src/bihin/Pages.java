package bihin;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Locale;

/**
 * 画面のHTMLを組み立てる。テンプレートエンジンは使わず、文字列で作っている。
 * 利用者が入力した文字は、必ず h() を通してから画面に出す。
 */
public class Pages {

    private static final DateTimeFormatter DAY =
            DateTimeFormatter.ofPattern("M月d日（E）", Locale.JAPANESE);
    private static final DateTimeFormatter TODAY =
            DateTimeFormatter.ofPattern("yyyy年M月d日（E）", Locale.JAPANESE);
    private static final DateTimeFormatter AT =
            DateTimeFormatter.ofPattern("M月d日 H:mm", Locale.JAPANESE);

    // ---------- 一覧 ----------

    public static String list(List<Item> items, String message) {
        LocalDate today = LocalDate.now();
        long lent = items.stream().filter(Item::isLent).count();
        long late = items.stream().filter(it -> it.isOverdue(today)).count();

        StringBuilder rows = new StringBuilder();
        for (Item it : items) {
            boolean overdue = it.isOverdue(today);
            rows.append("<tr").append(overdue ? " class=\"late\"" : "").append(">")
                .append("<td class=\"code\">").append(h(it.code())).append("</td>")
                .append("<td>").append(h(it.name())).append("<span class=\"place\">")
                .append(h(it.place())).append("</span></td>");

            if (it.isLent()) {
                rows.append("<td class=\"state\"><span class=\"stamp\">貸出中</span></td>")
                    .append("<td>").append(h(it.borrower())).append("<span class=\"place\">")
                    .append(h(it.dept())).append("</span></td>")
                    .append("<td class=\"due\">").append(DAY.format(it.dueOn()));
                if (overdue) {
                    long days = ChronoUnit.DAYS.between(it.dueOn(), today);
                    rows.append("<span class=\"late-note\">").append(days).append("日過ぎています</span>");
                }
                rows.append("</td>")
                    .append("<td class=\"act\"><form method=\"post\" action=\"/return\">")
                    .append("<input type=\"hidden\" name=\"code\" value=\"").append(h(it.code())).append("\">")
                    .append("<button class=\"btn sub\">返却する</button></form></td>");
            } else {
                rows.append("<td class=\"state\"><span class=\"free\">貸出可</span></td>")
                    .append("<td class=\"none\">―</td><td class=\"none\">―</td>")
                    .append("<td class=\"act\"><a class=\"btn\" href=\"/lend?code=")
                    .append(h(it.code())).append("\">貸し出す</a></td>");
            }
            rows.append("</tr>");
        }

        String summary = items.size() + "点のうち、" + lent + "点を貸し出しています。";
        if (late > 0) {
            summary += "<strong>返却予定日を過ぎているものが" + late + "点</strong>あります。";
        }

        String body = flash(message)
                + "<p class=\"summary\">" + summary + "</p>"
                + "<table class=\"ledger\"><thead><tr>"
                + "<th>管理番号</th><th>品名・保管場所</th><th>状態</th>"
                + "<th>借りている人</th><th>返却予定日</th><th></th>"
                + "</tr></thead><tbody>" + rows + "</tbody></table>";
        return layout("一覧", body);
    }

    // ---------- 貸し出す ----------

    public static String lendForm(Item item, String error, String person, String dept, String due) {
        String defaultDue = due != null ? due : LocalDate.now().plusDays(7).toString();
        String body = "<h2>貸し出す</h2>"
                + "<p class=\"target\"><span class=\"code\">" + h(item.code()) + "</span>" + h(item.name()) + "</p>"
                + (error == null ? "" : "<p class=\"error\">" + h(error) + "</p>")
                + "<form method=\"post\" action=\"/lend\" class=\"sheet\">"
                + "<input type=\"hidden\" name=\"code\" value=\"" + h(item.code()) + "\">"
                + "<label for=\"person\">借りる人の名前</label>"
                + "<input id=\"person\" name=\"person\" required value=\"" + h(nz(person)) + "\" autocomplete=\"off\">"
                + "<label for=\"dept\">部署</label>"
                + "<input id=\"dept\" name=\"dept\" list=\"depts\" value=\"" + h(nz(dept)) + "\" autocomplete=\"off\">"
                + "<datalist id=\"depts\"><option>総務部<option>営業部<option>製造部<option>技術開発部<option>品質管理部</datalist>"
                + "<label for=\"due\">返却予定日</label>"
                + "<input id=\"due\" name=\"due\" type=\"date\" required value=\"" + h(defaultDue) + "\">"
                + "<p class=\"hint\">決まっていなければ、1週間後のままで大丈夫です。</p>"
                + "<div class=\"buttons\"><button class=\"btn\">貸し出す</button>"
                + "<a class=\"back\" href=\"/\">一覧に戻る</a></div>"
                + "</form>";
        return layout("貸し出す", body);
    }

    // ---------- 備品の登録 ----------

    public static String newItemForm(String error, String code, String name, String place) {
        String body = "<h2>備品を登録する</h2>"
                + "<p class=\"lead\">新しく買った備品を、貸し出しの対象に加えます。</p>"
                + (error == null ? "" : "<p class=\"error\">" + h(error) + "</p>")
                + "<form method=\"post\" action=\"/items/new\" class=\"sheet\">"
                + "<label for=\"code\">管理番号</label>"
                + "<input id=\"code\" name=\"code\" required placeholder=\"例：PC-04\" value=\"" + h(nz(code)) + "\">"
                + "<label for=\"name\">品名</label>"
                + "<input id=\"name\" name=\"name\" required value=\"" + h(nz(name)) + "\">"
                + "<label for=\"place\">保管場所</label>"
                + "<input id=\"place\" name=\"place\" placeholder=\"例：総務部 棚A\" value=\"" + h(nz(place)) + "\">"
                + "<div class=\"buttons\"><button class=\"btn\">登録する</button>"
                + "<a class=\"back\" href=\"/\">一覧に戻る</a></div>"
                + "</form>";
        return layout("備品を登録する", body);
    }

    // ---------- 履歴 ----------

    public static String history(List<HistoryEntry> list) {
        StringBuilder rows = new StringBuilder();
        for (HistoryEntry e : list) {
            rows.append("<tr><td class=\"at\">").append(AT.format(e.at())).append("</td>")
                .append("<td><span class=\"tag tag-").append(tagClass(e.action())).append("\">")
                .append(h(e.action())).append("</span></td>")
                .append("<td class=\"code\">").append(h(e.code())).append("</td>")
                .append("<td>").append(h(e.itemName())).append("</td>")
                .append("<td>").append(h(e.person())).append("</td></tr>");
        }
        String body = "<h2>履歴</h2>";
        if (list.isEmpty()) {
            body += "<p class=\"lead\">まだ記録がありません。一覧から備品を貸し出すと、ここに残ります。</p>";
        } else {
            body += "<table class=\"ledger\"><thead><tr><th>日時</th><th>内容</th><th>管理番号</th>"
                    + "<th>品名</th><th>借りた人</th></tr></thead><tbody>" + rows + "</tbody></table>";
        }
        return layout("履歴", body);
    }

    // ---------- 共通部分 ----------

    private static String layout(String title, String body) {
        return "<!DOCTYPE html><html lang=\"ja\"><head><meta charset=\"UTF-8\">"
                + "<meta name=\"viewport\" content=\"width=device-width, initial-scale=1\">"
                + "<title>" + h(title) + "｜備品貸出帳</title>"
                + "<link rel=\"stylesheet\" href=\"/static/style.css\"></head><body>"
                + "<header class=\"top\"><div class=\"inner\">"
                + "<h1><a href=\"/\">備品貸出帳</a><span class=\"owner\">総務部</span></h1>"
                + "<p class=\"today\">" + TODAY.format(LocalDate.now()) + "</p>"
                + "<nav><a href=\"/\">一覧</a><a href=\"/history\">履歴</a><a href=\"/items/new\">備品を登録</a></nav>"
                + "</div></header>"
                + "<main class=\"inner\">" + body + "</main>"
                + "</body></html>";
    }

    private static String flash(String message) {
        return message == null || message.isBlank() ? "" : "<p class=\"flash\">" + h(message) + "</p>";
    }

    private static String tagClass(String action) {
        return switch (action) {
            case "貸出" -> "lend";
            case "返却" -> "back";
            default -> "add";
        };
    }

    private static String nz(String s) {
        return s == null ? "" : s;
    }

    /** HTMLとして意味を持つ文字を置き換える（入力欄に<script>などを入れられても動かないように） */
    static String h(String s) {
        if (s == null) return "";
        return s.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;")
                .replace("\"", "&quot;").replace("'", "&#39;");
    }
}

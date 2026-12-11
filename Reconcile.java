import java.io.IOException;
import java.math.BigDecimal;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;

/**
 * Daily reconciliation: does every payment in our ledger match what the bank settled?
 *
 * data/ledger.csv           ours:      payment_id, amount (dollars, like 125.50), status
 * data/bank_settlement.csv  the bank:  trace_id, payment_id, amount_cents (like 12550), type (CREDIT or RETURN)
 *
 * Run: java Reconcile.java
 */
public class Reconcile {

    /**
     * Cents the bank settled for each payment: {payment_id: cents}. Adds up the CREDIT lines.
     * The bank sometimes sends the same line twice: a trace_id is the same money, so it counts once.
     * Different trace_ids for one payment are separate parts and all count.
     */
    static Map<String, Long> settledCents(List<Map<String, String>> bank) {
        Map<String, Long> settled = new HashMap<>();
        Set<String> seenTraces = new HashSet<>();
        for (Map<String, String> row : bank) {
            if (row.get("type").equals("CREDIT") && seenTraces.add(row.get("trace_id"))) {
                String pid = row.get("payment_id");
                settled.merge(pid, Long.parseLong(row.get("amount_cents")), Long::sum);
            }
        }
        return settled;
    }

    /** Return {payment_id: result}. Results: matched, amount_mismatch, returned, missing_at_bank, not_in_ledger. */
    static Map<String, String> reconcile(List<Map<String, String>> ledger, List<Map<String, String>> bank) {
        Map<String, Long> settled = settledCents(bank);
        // Payments the customer's bank sent back. settledCents() only adds up CREDIT lines, so look here.
        Set<String> returned = new HashSet<>();
        for (Map<String, String> row : bank) {
            if (row.get("type").equals("RETURN")) returned.add(row.get("payment_id"));
        }
        Map<String, String> results = new TreeMap<>();
        for (Map<String, String> row : ledger) {
            String pid = row.get("payment_id");
            // Checked first: a returned payment's CREDIT still matches the ledger amount.
            if (returned.contains(pid)) {
                results.put(pid, "returned");
            } else if (!settled.containsKey(pid)) {
                results.put(pid, "missing_at_bank");
            } else if (toCents(row.get("amount")) == settled.get(pid)) {
                results.put(pid, "matched");
            } else {
                results.put(pid, "amount_mismatch");
            }
        }

        for (String pid : settled.keySet()) {
            results.putIfAbsent(pid, "not_in_ledger");
        }
        return results;
    }

    /** Dollars as text (like "19.99") to exact cents (1999). BigDecimal avoids double rounding errors. */
    static long toCents(String dollars) {
        return new BigDecimal(dollars).movePointRight(2).longValueExact();
    }

    static List<Map<String, String>> load(String name) throws IOException {
        List<String> lines = Files.readAllLines(Path.of("data", name));
        String[] header = lines.get(0).split(",");
        List<Map<String, String>> rows = new ArrayList<>();
        for (String line : lines.subList(1, lines.size())) {
            if (line.isBlank()) continue;
            String[] cells = line.split(",");
            Map<String, String> row = new HashMap<>();
            for (int i = 0; i < header.length; i++) row.put(header[i], cells[i]);
            rows.add(row);
        }
        return rows;
    }

    public static void main(String[] args) throws IOException {
        reconcile(load("ledger.csv"), load("bank_settlement.csv"))
                .forEach((pid, result) -> System.out.println(pid + "  " + result));
    }
}

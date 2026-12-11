import java.util.List;
import java.util.Map;

/**
 * Tests for Reconcile. No framework: run from this folder with
 *
 *   java ReconcileTest.java
 *
 * (Java 22+ compiles Reconcile.java from the same folder automatically.)
 * Exits with status 1 if any test fails.
 */
public class ReconcileTest {

    static int failures = 0;

    public static void main(String[] args) {
        // P1: ledger is in dollars, bank is in cents; equal amounts must match to the cent.
        assertResult("P1: 125.50 dollars vs 12550 cents", "125.50", "12550", "matched");
        // 19.99 * 100 in double is 1998.9999999999998: guards against a naive float conversion.
        assertResult("P1: 19.99 dollars vs 1999 cents", "19.99", "1999", "matched");
        assertResult("P1: whole dollars 840.00 vs 84000 cents", "840.00", "84000", "matched");
        // A real one-cent difference must still be a mismatch.
        assertResult("P1: 19.99 dollars vs 1998 cents", "19.99", "1998", "amount_mismatch");

        // P2: a payment with a RETURN line came back from the customer's bank and must show "returned",
        // even though its CREDIT amount matches the ledger (that is what hides it, as with P-1004 today).
        check("P2: CREDIT then RETURN is returned",
                List.of(ledgerRow("P-1", "1200.00")),
                List.of(bankRow("T-1", "P-1", "120000", "CREDIT"), bankRow("T-2", "P-1", "120000", "RETURN")),
                "P-1", "returned");
        // A RETURN for one payment must not mark another payment as returned.
        check("P2: payment without RETURN stays matched",
                List.of(ledgerRow("P-1", "50.00"), ledgerRow("P-2", "50.00")),
                List.of(bankRow("T-1", "P-1", "5000", "CREDIT"), bankRow("T-2", "P-1", "5000", "RETURN"),
                        bankRow("T-3", "P-2", "5000", "CREDIT")),
                "P-2", "matched");

        // P3: the bank sent the same line twice (same trace_id, like T-5007 for P-1007).
        // The same trace number is the same money and must be counted once.
        assertEquals("P3: same trace_id sent twice is counted once",
                Map.of("P-7", 250000L),
                Reconcile.settledCents(List.of(
                        bankRow("T-7", "P-7", "250000", "CREDIT"), bankRow("T-7", "P-7", "250000", "CREDIT"))));
        // Two different trace numbers for one payment are two real parts: both count.
        assertEquals("P3: two different trace_ids for one payment both count",
                Map.of("P-8", 3000L),
                Reconcile.settledCents(List.of(
                        bankRow("T-10", "P-8", "1000", "CREDIT"), bankRow("T-11", "P-8", "2000", "CREDIT"))));
        // End to end, as in today's report: P-1007 is 2500.00 in the ledger, sent twice by the bank.
        check("P3: payment with a duplicated bank line is matched",
                List.of(ledgerRow("P-7", "2500.00")),
                List.of(bankRow("T-7", "P-7", "250000", "CREDIT"), bankRow("T-7", "P-7", "250000", "CREDIT")),
                "P-7", "matched");

        if (failures > 0) {
            System.out.println(failures + " test(s) failed");
            System.exit(1);
        }
        System.out.println("all tests passed");
    }

    static void assertEquals(String name, Object expected, Object actual) {
        if (expected.equals(actual)) {
            System.out.println("PASS  " + name);
        } else {
            failures++;
            System.out.println("FAIL  " + name + ": expected " + expected + ", got " + actual);
        }
    }

    static void assertResult(String name, String ledgerDollars, String bankCents, String expected) {
        check(name, List.of(ledgerRow("P-1", ledgerDollars)),
                List.of(bankRow("T-1", "P-1", bankCents, "CREDIT")), "P-1", expected);
    }

    static Map<String, String> ledgerRow(String pid, String dollars) {
        return Map.of("payment_id", pid, "amount", dollars, "status", "sent");
    }

    static Map<String, String> bankRow(String trace, String pid, String cents, String type) {
        return Map.of("trace_id", trace, "payment_id", pid, "amount_cents", cents, "type", type);
    }

    static void check(String name, List<Map<String, String>> ledger, List<Map<String, String>> bank,
                      String pid, String expected) {
        String actual = Reconcile.reconcile(ledger, bank).get(pid);
        if (expected.equals(actual)) {
            System.out.println("PASS  " + name);
        } else {
            failures++;
            System.out.println("FAIL  " + name + ": expected " + expected + ", got " + actual);
        }
    }
}

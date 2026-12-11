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

        if (failures > 0) {
            System.out.println(failures + " test(s) failed");
            System.exit(1);
        }
        System.out.println("all tests passed");
    }

    static void assertResult(String name, String ledgerDollars, String bankCents, String expected) {
        List<Map<String, String>> ledger = List.of(
                Map.of("payment_id", "P-1", "amount", ledgerDollars, "status", "sent"));
        List<Map<String, String>> bank = List.of(
                Map.of("trace_id", "T-1", "payment_id", "P-1", "amount_cents", bankCents, "type", "CREDIT"));

        String actual = Reconcile.reconcile(ledger, bank).get("P-1");
        if (expected.equals(actual)) {
            System.out.println("PASS  " + name);
        } else {
            failures++;
            System.out.println("FAIL  " + name + ": expected " + expected + ", got " + actual);
        }
    }
}

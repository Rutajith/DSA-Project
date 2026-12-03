import java.util.*;

/**
 * BLOOD BANK INVENTORY MANAGEMENT  (Subject 26SC1203E - DSA-1)
 * Team: Bhuvan Karthik (2620030434), Rutajith Singh (2620030545)
 *
 * Which module technique is used where:
 *   M1  Cost mindset : operation counting, brute force vs optimised benchmark,
 *                      worst-case thinking, asserts for edge cases   -> Benchmark, selfTest
 *   M2  Recursion    : recursive stock total, backtracking (take it / leave it)
 *                      to match a request with sealed batches        -> Recursion
 *   M3  Patterns     : dynamic array, slow/fast pointers (remove expired),
 *                      prefix sums, sliding window, difference array,
 *                      prefix sum + hash map, string normalising     -> UnitList, Analytics
 *
 * Compile:  javac BloodBankInventory.java
 * Run demo: java -ea BloodBankInventory
 * Run menu: java BloodBankInventory menu
 */
public class BloodBankInventory {

    // ------------------------------------------------------------------ constants
    static final String[] GROUPS = {"O-", "O+", "A-", "A+", "B-", "B+", "AB-", "AB+"};
    static final int SHELF_LIFE = 35;      // days a unit stays usable
    static final int LOW_STOCK = 3;        // alert when a group has fewer units
    static final int DAYS = 366;           // size of the daily-donation array

    // CAN_GIVE[donorGroup][recipientGroup]  (indices follow GROUPS)
    static final boolean[][] CAN_GIVE = new boolean[8][8];
    static {
        int[][] receivers = {
            {0, 1, 2, 3, 4, 5, 6, 7},  // O-  -> everyone
            {1, 3, 5, 7},              // O+  -> O+, A+, B+, AB+
            {2, 3, 6, 7},              // A-  -> A-, A+, AB-, AB+
            {3, 7},                    // A+  -> A+, AB+
            {4, 5, 6, 7},              // B-  -> B-, B+, AB-, AB+
            {5, 7},                    // B+  -> B+, AB+
            {6, 7},                    // AB- -> AB-, AB+
            {7}                        // AB+ -> AB+
        };
        for (int d = 0; d < 8; d++)
            for (int r : receivers[d]) CAN_GIVE[d][r] = true;
    }

    /** M3 strings: trim + upper-case, then look up. Returns -1 if invalid. */
    static int groupIndex(String text) {
        if (text == null) return -1;
        String s = text.trim().toUpperCase();
        for (int i = 0; i < GROUPS.length; i++)
            if (GROUPS[i].equals(s)) return i;
        return -1;
    }

    // ------------------------------------------------------------------ data
    static class Unit {
        final int id, group, donatedDay, expiryDay;
        final String donor;
        Unit(int id, String donor, int group, int donatedDay) {
            this.id = id; this.donor = donor; this.group = group;
            this.donatedDay = donatedDay;
            this.expiryDay = donatedDay + SHELF_LIFE;
        }
        public String toString() {
            return String.format("#%d %-3s donor=%-8s donated=day %d expires=day %d",
                    id, GROUPS[group], donor, donatedDay, expiryDay);
        }
    }

    /** M3: a tiny dynamic array (doubles when full) - add is amortised O(1). */
    static class UnitList {
        Unit[] data = new Unit[4];
        int size = 0;

        void add(Unit u) {
            if (size == data.length) data = Arrays.copyOf(data, size * 2);
            data[size++] = u;
        }

        Unit get(int i) {                                   // O(1)
            if (i < 0 || i >= size) throw new IndexOutOfBoundsException("index " + i);
            return data[i];
        }

        void removeAt(int pos) {                            // O(n): shift left
            for (int i = pos; i < size - 1; i++) data[i] = data[i + 1];
            data[--size] = null;
        }

        /** M3 two pointers, same direction: keep only unexpired units. O(n), O(1) space. */
        int removeExpired(int today, int[] stock) {
            int slow = 0;                                   // next slot for a good unit
            for (int fast = 0; fast < size; fast++) {
                if (data[fast].expiryDay >= today) data[slow++] = data[fast];
                else stock[data[fast].group]--;             // expired: update the counter
            }
            int removed = size - slow;
            for (int i = slow; i < size; i++) data[i] = null;
            size = slow;
            return removed;
        }
    }

    // ------------------------------------------------------------------ inventory
    static class Inventory {
        final UnitList units = new UnitList();
        final int[] stock = new int[8];            // counter per group: O(1) availability check
        final int[] daily = new int[DAYS];         // donations received on each day
        int nextId = 1;

        Unit addDonation(String donor, String group, int day) {
            int g = groupIndex(group);
            if (g < 0) throw new IllegalArgumentException("Invalid blood group: " + group);
            if (day < 0 || day >= DAYS) throw new IllegalArgumentException("Day must be 0.." + (DAYS - 1));
            Unit u = new Unit(nextId++, donor, g, day);
            units.add(u);
            stock[g]++;
            daily[day]++;
            return u;
        }

        /** Issue ONE unit for a recipient. Exact group first, then earliest expiry (FEFO). O(n). */
        Unit issueOne(String recipientGroup, int today) {
            int r = groupIndex(recipientGroup);
            if (r < 0) throw new IllegalArgumentException("Invalid blood group: " + recipientGroup);
            int best = -1;
            for (int i = 0; i < units.size; i++) {
                Unit u = units.get(i);
                if (u.expiryDay < today || !CAN_GIVE[u.group][r]) continue;
                if (best == -1 || better(u, units.get(best), r)) best = i;
            }
            if (best == -1) return null;
            Unit chosen = units.get(best);
            units.removeAt(best);
            stock[chosen.group]--;
            return chosen;
        }

        private boolean better(Unit a, Unit b, int r) {
            boolean exactA = a.group == r, exactB = b.group == r;
            if (exactA != exactB) return exactA;            // keep scarce universal blood
            return a.expiryDay < b.expiryDay;               // first-expiring, first-out
        }

        List<Unit> issue(String recipientGroup, int count, int today) {
            List<Unit> given = new ArrayList<>();
            for (int i = 0; i < count; i++) {
                Unit u = issueOne(recipientGroup, today);
                if (u == null) break;
                given.add(u);
            }
            return given;
        }

        int removeExpired(int today) { return units.removeExpired(today, stock); }

        void report() {
            System.out.println("  Group | Units");
            System.out.println("  ------+------");
            for (int g = 0; g < 8; g++)
                System.out.printf("  %-5s | %d%s%n", GROUPS[g], stock[g], stock[g] < LOW_STOCK ? "   <-- LOW" : "");
            System.out.println("  Total in stock (recursive): " + Recursion.totalUnits(stock, 0));
        }

        List<String> lowStockAlerts() {
            List<String> out = new ArrayList<>();
            for (int g = 0; g < 8; g++)
                if (stock[g] < LOW_STOCK) out.add(GROUPS[g] + " (" + stock[g] + " left)");
            return out;
        }
    }

    // ------------------------------------------------------------------ M2: recursion
    static class Recursion {
        /** Base case: past the last slot -> 0.  Recursive case: this slot + the rest. O(n) time, O(n) stack. */
        static int totalUnits(int[] stock, int i) {
            if (i == stock.length) return 0;
            return stock[i] + totalUnits(stock, i + 1);
        }

        /**
         * Backtracking (take it or leave it): a hospital transfer must use whole sealed batches.
         * Can some of the batches add up to exactly 'need' units? chosen = the batches used.
         * Worst case O(2^n), so only for small n (n <= 20 - see Module 1 feasibility table).
         */
        static boolean batchesSumTo(int[] batches, int i, int need, List<Integer> chosen) {
            if (need == 0) return true;                     // base: exact match
            if (i == batches.length || need < 0) return false;
            chosen.add(batches[i]);                         // choose
            if (batchesSumTo(batches, i + 1, need - batches[i], chosen)) return true;
            chosen.remove(chosen.size() - 1);               // undo
            return batchesSumTo(batches, i + 1, need, chosen);   // leave it
        }
    }

    // ------------------------------------------------------------------ M3: array patterns
    static class Analytics {
        /** Prefix sums: p[i] = a[0] + ... + a[i-1]. Build O(n), each query O(1). */
        static int[] buildPrefix(int[] a) {
            int[] p = new int[a.length + 1];
            for (int i = 0; i < a.length; i++) p[i + 1] = p[i] + a[i];
            return p;
        }

        static int rangeSum(int[] p, int l, int r) { return p[r + 1] - p[l]; }

        /** Fixed sliding window: busiest k consecutive days. O(n). */
        static int busiestWindow(int[] a, int k) {
            if (k <= 0 || k > a.length) throw new IllegalArgumentException("bad window size");
            int sum = 0;
            for (int i = 0; i < k; i++) sum += a[i];
            int best = sum;
            for (int i = k; i < a.length; i++) {
                sum += a[i] - a[i - k];                     // add new day, drop old day
                best = Math.max(best, sum);
            }
            return best;
        }

        /** Variable sliding window: fewest consecutive days that collect at least 'target' units (values >= 0). */
        static int shortestWindowAtLeast(int[] a, int target) {
            int left = 0, sum = 0, best = Integer.MAX_VALUE;
            for (int right = 0; right < a.length; right++) {
                sum += a[right];
                while (sum >= target) {                     // valid: try to shrink
                    best = Math.min(best, right - left + 1);
                    sum -= a[left++];
                }
            }
            return best == Integer.MAX_VALUE ? -1 : best;
        }

        /** Difference array: many "camp collects v units/day on days l..r" updates, O(1) each, one O(n) rebuild. */
        static int[] applyCamps(int n, int[][] camps) {
            int[] diff = new int[n + 1];
            for (int[] c : camps) {                         // c = {l, r, v}
                diff[c[0]] += c[2];
                diff[c[1] + 1] -= c[2];
            }
            int[] a = new int[n];
            int run = 0;
            for (int i = 0; i < n; i++) { run += diff[i]; a[i] = run; }
            return a;
        }

        /** Prefix sum + hash map: how many day-ranges collect exactly k units? O(n) time, O(n) space. */
        static int countRangesWithSum(int[] a, int k) {
            Map<Integer, Integer> seen = new HashMap<>();
            seen.put(0, 1);
            int sum = 0, count = 0;
            for (int x : a) {
                sum += x;
                count += seen.getOrDefault(sum - k, 0);
                seen.merge(sum, 1, Integer::sum);
            }
            return count;
        }
    }

    // ------------------------------------------------------------------ M1: cost mindset
    static class Benchmark {
        static long ops;

        /** Brute force: compare every pair of donor IDs. O(n^2) time, O(1) space. */
        static boolean dupBrute(int[] ids) {
            for (int i = 0; i < ids.length; i++)
                for (int j = i + 1; j < ids.length; j++) { ops++; if (ids[i] == ids[j]) return true; }
            return false;
        }

        /** Sort + scan. O(n log n) time. */
        static boolean dupSort(int[] ids) {
            int[] b = ids.clone();
            Arrays.sort(b);
            ops += (long) (b.length * (Math.log(Math.max(2, b.length)) / Math.log(2)));  // approx sort cost
            for (int i = 1; i < b.length; i++) { ops++; if (b[i] == b[i - 1]) return true; }
            return false;
        }

        /** HashSet. O(n) expected time, O(n) space - the time-space trade-off. */
        static boolean dupHash(int[] ids) {
            Set<Integer> seen = new HashSet<>();
            for (int id : ids) { ops++; if (!seen.add(id)) return true; }
            return false;
        }

        static void run() {
            System.out.println("  Task: does any donor ID repeat? (all distinct = worst case)");
            System.out.printf("  %-7s %-14s %-12s %-10s%n", "n", "brute ops", "sort ops", "hash ops");
            long pb = 0, ps = 0, ph = 0;
            for (int n = 2500; n <= 20000; n *= 2) {
                int[] ids = new int[n];
                for (int i = 0; i < n; i++) ids[i] = i;
                ops = 0; dupBrute(ids); long b = ops;
                ops = 0; dupSort(ids);  long s = ops;
                ops = 0; dupHash(ids);  long h = ops;
                System.out.printf("  %-7d %-14d %-12d %-10d", n, b, s, h);
                if (pb > 0) System.out.printf("  growth x%.2f / x%.2f / x%.2f", (double) b / pb, (double) s / ps, (double) h / ph);
                System.out.println();
                pb = b; ps = s; ph = h;
            }
            System.out.println("  Doubling n multiplies brute force by 4 (n^2), sort by ~2.1 (n log n), hash by 2 (n).");
        }
    }

    // ------------------------------------------------------------------ tests (run with -ea)
    static void selfTest() {
        // M1: edge cases
        assert groupIndex(" ab+ ") == 7 && groupIndex("Z+") == -1 && groupIndex(null) == -1;
        Inventory inv = new Inventory();
        assert inv.issueOne("O-", 0) == null;                       // empty bank
        inv.addDonation("T1", "O-", 0);
        inv.addDonation("T2", "A+", 1);
        assert inv.issueOne("O-", 0).group == groupIndex("O-");     // O- only takes O-
        assert inv.issueOne("AB+", 5).group == groupIndex("A+");    // AB+ can take A+
        assert inv.issueOne("AB+", 5) == null;                      // nothing left
        // expiry: unit donated day 0 expires day 35
        inv.addDonation("T3", "B+", 0);
        assert inv.removeExpired(35) == 0 && inv.removeExpired(36) == 1 && inv.stock[groupIndex("B+")] == 0;
        // M2
        assert Recursion.totalUnits(new int[]{4, 8, 15}, 0) == 27;
        assert Recursion.batchesSumTo(new int[]{5, 3, 8, 2}, 0, 10, new ArrayList<>());
        assert !Recursion.batchesSumTo(new int[]{5, 5}, 0, 7, new ArrayList<>());
        // M3
        int[] a = {3, 1, 4, 1, 5};
        int[] p = Analytics.buildPrefix(a);
        assert Analytics.rangeSum(p, 1, 3) == 6;
        assert Analytics.busiestWindow(a, 2) == 6;
        assert Analytics.shortestWindowAtLeast(a, 9) == 3 && Analytics.shortestWindowAtLeast(a, 99) == -1;
        assert Arrays.equals(Analytics.applyCamps(5, new int[][]{{1, 3, 5}}), new int[]{0, 5, 5, 5, 0});
        assert Analytics.countRangesWithSum(new int[]{1, 2, 3}, 3) == 2;
        System.out.println("Self-tests passed (assertions enabled).");
    }

    // ------------------------------------------------------------------ demo
    static void demo() {
        Inventory bank = new Inventory();
        Random rnd = new Random(42);
        String[] names = {"Arun", "Bhavya", "Charan", "Divya", "Eshwar", "Farah", "Gopal", "Hema"};
        for (int i = 0; i < 60; i++)
            bank.addDonation(names[rnd.nextInt(names.length)] + i, GROUPS[rnd.nextInt(8)], rnd.nextInt(40));

        int today = 40;
        System.out.println("=== 1. Stock report (day " + today + ") ===");
        bank.report();

        System.out.println("\n=== 2. Remove expired units (two pointers, O(n)) ===");
        System.out.println("  Removed " + bank.removeExpired(today) + " expired unit(s).");
        bank.report();

        System.out.println("\n=== 3. Emergency: 2 units for an AB+ patient, 1 for an O- patient ===");
        for (Unit u : bank.issue("AB+", 2, today)) System.out.println("  Issued " + u);
        for (Unit u : bank.issue("O-", 1, today)) System.out.println("  Issued " + u);
        System.out.println("  Low-stock alerts: " + bank.lowStockAlerts());

        System.out.println("\n=== 4. Recursion: match sealed batches to a transfer request ===");
        int[] batches = {5, 3, 8, 2, 7};
        List<Integer> chosen = new ArrayList<>();
        boolean ok = Recursion.batchesSumTo(batches, 0, 15, chosen);
        System.out.println("  Need exactly 15 units from " + Arrays.toString(batches) + " -> " + (ok ? "use " + chosen : "not possible"));

        System.out.println("\n=== 5. Donation analytics (array patterns) ===");
        int[] p = Analytics.buildPrefix(bank.daily);
        System.out.println("  Donations on days 10..19 (prefix sums, O(1)):   " + Analytics.rangeSum(p, 10, 19));
        System.out.println("  Busiest 7-day stretch (fixed window):           " + Analytics.busiestWindow(bank.daily, 7) + " units");
        System.out.println("  Fewest days to collect 12 units (var. window):  " + Analytics.shortestWindowAtLeast(bank.daily, 12) + " day(s)");
        int[] camp = Analytics.applyCamps(14, new int[][]{{2, 5, 4}, {4, 9, 3}, {0, 13, 1}});
        System.out.println("  Camp plan, units/day via difference array:      " + Arrays.toString(camp));
        System.out.println("  Day-ranges that collect exactly 5 units:        " + Analytics.countRangesWithSum(bank.daily, 5));

        System.out.println("\n=== 6. Cost mindset: duplicate donor-ID check ===");
        Benchmark.run();
    }

    // ------------------------------------------------------------------ interactive menu
    static void menu() {
        Scanner in = new Scanner(System.in);
        Inventory bank = new Inventory();
        int today = 0;
        while (true) {
            System.out.println("\n--- BLOOD BANK (today = day " + today + ") ---");
            System.out.println("1 Add donation   2 Issue blood   3 Stock report   4 Remove expired");
            System.out.println("5 Low-stock alerts   6 Analytics   7 Benchmark   8 Set today   0 Exit");
            System.out.print("Choice: ");
            if (!in.hasNextLine()) return;
            String c = in.nextLine().trim();
            try {
                switch (c) {
                    case "1": {
                        System.out.print("Donor name: ");        String name = in.nextLine().trim();
                        System.out.print("Blood group: ");       String g = in.nextLine();
                        System.out.print("Donation day (0-365): "); int d = Integer.parseInt(in.nextLine().trim());
                        System.out.println("Saved: " + bank.addDonation(name, g, d));
                        break;
                    }
                    case "2": {
                        System.out.print("Recipient blood group: "); String g = in.nextLine();
                        System.out.print("Units needed: ");          int n = Integer.parseInt(in.nextLine().trim());
                        List<Unit> given = bank.issue(g, n, today);
                        for (Unit u : given) System.out.println("Issued " + u);
                        if (given.size() < n) System.out.println("Only " + given.size() + " of " + n + " unit(s) available!");
                        break;
                    }
                    case "3": bank.report(); break;
                    case "4": System.out.println("Removed " + bank.removeExpired(today) + " expired unit(s)."); break;
                    case "5": System.out.println("Low stock: " + bank.lowStockAlerts()); break;
                    case "6": {
                        int[] p = Analytics.buildPrefix(bank.daily);
                        System.out.print("From day: "); int l = Integer.parseInt(in.nextLine().trim());
                        System.out.print("To day: ");   int r = Integer.parseInt(in.nextLine().trim());
                        if (l < 0 || r >= DAYS || l > r) throw new IllegalArgumentException("Invalid day range");
                        System.out.println("Donations in range: " + Analytics.rangeSum(p, l, r));
                        break;
                    }
                    case "7": Benchmark.run(); break;
                    case "8": System.out.print("Today (day number): "); today = Integer.parseInt(in.nextLine().trim()); break;
                    case "0": return;
                    default: System.out.println("Unknown option.");
                }
            } catch (NumberFormatException e) {
                System.out.println("Please enter a valid number.");
            } catch (IllegalArgumentException e) {
                System.out.println("Error: " + e.getMessage());
            }
        }
    }

    public static void main(String[] args) {
        if (args.length > 0 && args[0].equalsIgnoreCase("menu")) { menu(); return; }
        selfTest();
        System.out.println();
        demo();
    }
}
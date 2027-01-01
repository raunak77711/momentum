package momentum.tools;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Random;
import java.util.concurrent.atomic.AtomicLong;
import java.util.function.Supplier;

import momentum.model.Activity;
import momentum.model.ActivityStatus;
import momentum.model.Category;
import momentum.model.Priority;
import momentum.model.User;
import momentum.model.Workspace;
import momentum.util.FileHandler;
import momentum.util.LoadReport;
import momentum.util.SearchUtil;
import momentum.util.SearchUtil.PartialField;
import momentum.util.SortUtil;
import momentum.util.SortUtil.SortField;

/**
 * Development tool (run with {@code ant benchmark}): measures the hand-written merge sort,
 * binary search and linear search on 100, 1,000 and 10,000 generated activities and writes
 * the measured numbers to docs/testing/performance-results.md.
 *
 * <p>Method: the data is generated from a fixed random seed, so every run uses the same
 * records. Each measurement is repeated (after a warm-up pass that lets the JIT compiler
 * optimise the code) and the median is reported, because single timings on a desktop are
 * noisy. Binary search is reported in two parts: the preprocessing (merge sort by the search
 * key) and the search itself. Comparison counts are also reported; unlike times they do not
 * depend on the computer, so they show the O(n log n), O(log n) and O(n) growth directly.
 */
public final class PerformanceBenchmark {

    private static final int[] SIZES = {100, 1_000, 10_000};
    private static final int RUNS = 11;            // measured repetitions; the median is reported
    private static final int SEARCH_QUERIES = 500; // searches per measurement (time per search = total / queries)
    private static final long SEED = 2026;

    private static final String[] VERBS = {"Read", "Revise", "Practise", "Write", "Plan", "Review", "Design",
        "Debug", "Research", "Sketch", "Train", "Study"};
    private static final String[] SUBJECTS = {"algorithms", "binary trees", "chapter 4", "report draft",
        "Swing layouts", "morning run", "linked lists", "portfolio", "lecture notes", "sorting",
        "database design", "interview questions", "guitar scales", "budget", "viva answers"};

    /** Results are added to this field so the JIT cannot remove the work being measured. */
    private static long sink;

    private record Timing(double median, double min, double max) {
    }

    private final StringBuilder md = new StringBuilder();

    private PerformanceBenchmark() {
    }

    public static void main(String[] args) throws IOException {
        Path output = Path.of(args.length > 0 ? args[0] : "docs/testing/performance-results.md");
        PerformanceBenchmark benchmark = new PerformanceBenchmark();
        System.out.println("Warming up...");
        benchmark.warmUp();
        System.out.println("Measuring...");
        benchmark.measure();
        benchmark.measureFiles();
        Files.createDirectories(output.toAbsolutePath().getParent());
        Files.writeString(output, benchmark.md.toString(), StandardCharsets.UTF_8);
        System.out.println("Wrote " + output.toAbsolutePath() + " (checksum " + sink + ")");
    }

    // ================================================================ data

    /** Generates n activities with realistic duplicates: about 180 distinct titles over two years of dates. */
    static List<Activity> generate(int n, long seed) {
        Random random = new Random(seed);
        LocalDate start = LocalDate.of(2025, 1, 1);
        LocalDateTime created = LocalDateTime.of(2025, 1, 1, 8, 0);
        Priority[] priorities = Priority.values();
        ActivityStatus[] statuses = ActivityStatus.values();
        List<Activity> list = new ArrayList<>(n);
        for (int i = 0; i < n; i++) {
            String subject = SUBJECTS[random.nextInt(SUBJECTS.length)];
            String title = VERBS[random.nextInt(VERBS.length)] + " " + subject;
            String description = "Session " + (i + 1) + ": notes about " + subject + ".";
            list.add(new Activity(i + 1, title, description, 1 + random.nextInt(6), start.plusDays(random.nextInt(730)),
                    5 * (1 + random.nextInt(48)), priorities[random.nextInt(priorities.length)],
                    statuses[random.nextInt(statuses.length)], Activity.NO_GOAL, created.plusMinutes(i), false));
        }
        return list;
    }

    // ================================================================ measuring

    private void warmUp() {
        for (int round = 0; round < 3; round++) {
            for (int n : SIZES) {
                List<Activity> data = generate(n, SEED + round);
                for (SortField field : SortField.values()) {
                    sink += SortUtil.sortActivities(data, field, true).size();
                }
                List<Activity> byTitle = SortUtil.mergeSort(data, SearchUtil.TITLE_ORDER);
                for (int q = 0; q < 200; q++) {
                    sink += SearchUtil.binarySearchByTitle(byTitle, data.get(q % n).getTitle()).size();
                    sink += SearchUtil.linearSearch(data, "run", PartialField.ALL).size();
                }
            }
        }
    }

    private void measure() {
        header();
        List<List<Activity>> datasets = new ArrayList<>();
        for (int n : SIZES) {
            datasets.add(generate(n, SEED));
        }

        // ---- merge sort times
        md.append("## 1. Merge sort\n\n");
        md.append("Median time to sort the whole list (a new sorted list is returned; the input is unchanged).\n\n");
        md.append("| Sort field | Direction | 100 records | 1,000 records | 10,000 records |\n|---|---|---:|---:|---:|\n");
        double[] dateAscending = new double[SIZES.length];
        for (SortField field : SortField.values()) {
            for (boolean ascending : new boolean[] {true, false}) {
                md.append("| ").append(field).append(" | ").append(ascending ? "Ascending" : "Descending");
                for (int s = 0; s < SIZES.length; s++) {
                    List<Activity> data = datasets.get(s);
                    Timing timing = time(() -> SortUtil.sortActivities(data, field, ascending).size(), repeats(SIZES[s]));
                    if (field == SortField.DATE && ascending) {
                        dateAscending[s] = timing.median();
                    }
                    md.append(" | ").append(ms(timing.median()));
                }
                md.append(" |\n");
            }
        }
        md.append("\nGrowth (sort by date, ascending): 1,000 vs 100 records took ")
                .append(ratio(dateAscending[1], dateAscending[0])).append(" as long; 10,000 vs 1,000 took ")
                .append(ratio(dateAscending[2], dateAscending[1]))
                .append(". For O(n log n) the expected factors are about 15x and 13.3x; times this small are also ")
                .append("affected by caching and timer resolution, so the comparison counts below are the cleaner measure.\n\n");

        md.append("### Comparisons made by merge sort (sort by date)\n\n");
        md.append("| Records (n) | Comparisons | n log2 n | Comparisons / (n log2 n) |\n|---:|---:|---:|---:|\n");
        for (int s = 0; s < SIZES.length; s++) {
            int n = SIZES[s];
            AtomicLong count = new AtomicLong();
            Comparator<Activity> counting = (a, b) -> {
                count.incrementAndGet();
                return SortUtil.BY_DATE.compare(a, b);
            };
            sink += SortUtil.mergeSort(datasets.get(s), counting).size();
            double nLogN = n * log2(n);
            md.append("| ").append(String.format(Locale.ROOT, "%,d", n)).append(" | ")
                    .append(String.format(Locale.ROOT, "%,d", count.get())).append(" | ")
                    .append(String.format(Locale.ROOT, "%,.0f", nLogN)).append(" | ")
                    .append(String.format(Locale.ROOT, "%.2f", count.get() / nLogN)).append(" |\n");
        }

        // ---- binary search
        md.append("\n## 2. Binary search (exact match)\n\n");
        md.append("Binary search needs the list sorted by the same key it searches. The preprocessing is that merge sort; ")
                .append("the search time is the average of ").append(SEARCH_QUERIES)
                .append(" searches for existing titles or dates (each search returns every matching record).\n\n");
        md.append("| Search | Records (n) | Preprocessing: merge sort (ms) | Search only (microseconds per search) "
                + "| Comparisons per search | 2 x log2 n | Average matches |\n|---|---:|---:|---:|---:|---:|---:|\n");
        double[] titlePreprocess = new double[SIZES.length];
        double[] titleSearch = new double[SIZES.length];
        for (int s = 0; s < SIZES.length; s++) {
            int n = SIZES[s];
            List<Activity> data = datasets.get(s);
            List<String> titles = sampleKeys(data, a -> a.getTitle());
            Timing preprocess = time(() -> SortUtil.mergeSort(data, SearchUtil.TITLE_ORDER).size(), repeats(n));
            List<Activity> sorted = SortUtil.mergeSort(data, SearchUtil.TITLE_ORDER);
            Timing search = time(() -> {
                long found = 0;
                for (String title : titles) {
                    found += SearchUtil.binarySearchByTitle(sorted, title).size();
                }
                return found;
            }, 1);
            titlePreprocess[s] = preprocess.median();
            titleSearch[s] = search.median() / titles.size();
            long[] counts = countTitleComparisons(sorted, titles);
            md.append("| Title | ").append(String.format(Locale.ROOT, "%,d", n)).append(" | ").append(ms(preprocess.median()))
                    .append(" | ").append(us(titleSearch[s])).append(" | ")
                    .append(String.format(Locale.ROOT, "%.1f", counts[0] / (double) titles.size())).append(" | ")
                    .append(String.format(Locale.ROOT, "%.1f", 2 * log2(n))).append(" | ")
                    .append(String.format(Locale.ROOT, "%.1f", counts[1] / (double) titles.size())).append(" |\n");
        }
        for (int s = 0; s < SIZES.length; s++) {
            int n = SIZES[s];
            List<Activity> data = datasets.get(s);
            List<LocalDate> dates = sampleKeys(data, Activity::getDate);
            Timing preprocess = time(() -> SortUtil.mergeSort(data, SearchUtil.DATE_ORDER).size(), repeats(n));
            List<Activity> sorted = SortUtil.mergeSort(data, SearchUtil.DATE_ORDER);
            Timing search = time(() -> {
                long found = 0;
                for (LocalDate date : dates) {
                    found += SearchUtil.binarySearchByDate(sorted, date).size();
                }
                return found;
            }, 1);
            long[] counts = countDateComparisons(sorted, dates);
            md.append("| Date | ").append(String.format(Locale.ROOT, "%,d", n)).append(" | ").append(ms(preprocess.median()))
                    .append(" | ").append(us(search.median() / dates.size())).append(" | ")
                    .append(String.format(Locale.ROOT, "%.1f", counts[0] / (double) dates.size())).append(" | ")
                    .append(String.format(Locale.ROOT, "%.1f", 2 * log2(n))).append(" | ")
                    .append(String.format(Locale.ROOT, "%.1f", counts[1] / (double) dates.size())).append(" |\n");
        }
        md.append("\nEach search runs a lower-bound and an upper-bound binary search (so that duplicates are all found), ")
                .append("which is why the comparisons are close to 2 x log2 n rather than log2 n. The search time also ")
                .append("includes copying the k matching records into the result, so a search costs O(log n + k); with ")
                .append("about 180 distinct titles, k grows with n. Times of around one microsecond are close to the ")
                .append("overhead of the measurement itself and need not grow smoothly with n; the comparison counts do.\n");

        // ---- linear search
        md.append("\n## 3. Linear search (partial match)\n\n");
        md.append("Average of ").append(SEARCH_QUERIES).append(" searches for parts of words such as \"run\" or \"tree\". ")
                .append("Linear search needs no preprocessing and examines every record once.\n\n");
        md.append("| Search in | Records (n) | Microseconds per search | Records examined | Average matches |\n"
                + "|---|---:|---:|---:|---:|\n");
        String[] needles = {"run", "tree", "draft", "2026-03", "swing", "note", "plan", "viva", "budget", "xyz"};
        double[] linearTitle = new double[SIZES.length];
        for (PartialField field : new PartialField[] {PartialField.TITLE, PartialField.ALL}) {
            for (int s = 0; s < SIZES.length; s++) {
                int n = SIZES[s];
                List<Activity> data = datasets.get(s);
                long[] matches = new long[1];
                Timing timing = time(() -> {
                    long found = 0;
                    for (int q = 0; q < SEARCH_QUERIES; q++) {
                        found += SearchUtil.linearSearch(data, needles[q % needles.length], field).size();
                    }
                    matches[0] = found;
                    return found;
                }, 1);
                double perSearch = timing.median() / SEARCH_QUERIES;
                if (field == PartialField.TITLE) {
                    linearTitle[s] = perSearch;
                }
                md.append("| ").append(field).append(" | ").append(String.format(Locale.ROOT, "%,d", n)).append(" | ")
                        .append(us(perSearch)).append(" | ").append(String.format(Locale.ROOT, "%,d", n)).append(" | ")
                        .append(String.format(Locale.ROOT, "%.1f", matches[0] / (double) SEARCH_QUERIES)).append(" |\n");
            }
        }

        // ---- comparison
        md.append("\n## 4. One exact title lookup: binary search including its preprocessing, against linear search\n\n");
        md.append("| Records (n) | Merge sort + one binary search (microseconds) | One binary search on already sorted data "
                + "(microseconds) | One linear search over titles (microseconds) |\n|---:|---:|---:|---:|\n");
        for (int s = 0; s < SIZES.length; s++) {
            md.append("| ").append(String.format(Locale.ROOT, "%,d", SIZES[s])).append(" | ")
                    .append(us(titlePreprocess[s] + titleSearch[s])).append(" | ").append(us(titleSearch[s]))
                    .append(" | ").append(us(linearTitle[s])).append(" |\n");
        }
        md.append("\nThe linear search column is a partial (contains) search, so it does slightly more work per record ")
                .append("than an exact comparison would; it is shown for scale. Sorting first only pays off when the ")
                .append("same sorted list is searched many times. In Momentum the list is re-sorted for each exact ")
                .append("search because the records may have changed, which is why the Activities screen reports the ")
                .append("preprocessing and the search time separately.\n");
    }

    /**
     * Section 5: how long the files take to load at sign-in and to save after a change.
     * Uses a temporary folder that is deleted afterwards.
     */
    private void measureFiles() throws IOException {
        md.append("\n## 5. Loading and saving the data files\n\n");
        md.append("Load = reading a user's files at sign-in: parsing the CSV, validating every row, and rebuilding the ")
                .append("ArrayList, the category HashSet and the recent Queue. Save = writing activities.csv after a ")
                .append("change (CSV text, temporary file, atomic move). Repeated reads are served from the operating ")
                .append("system's file cache, so the first sign-in after a restart of the computer can be slower.\n\n");
        md.append("| Records (n) | activities.csv size | Load at sign-in (ms) | Save activities after a change (ms) |\n"
                + "|---:|---:|---:|---:|\n");
        Path dir = Files.createTempDirectory("momentum-benchmark");
        try {
            for (int n : SIZES) {
                User user = new User("bench" + n, "Benchmark User", "salt", "hash", 1, LocalDateTime.of(2025, 1, 1, 8, 0));
                Workspace workspace = new Workspace(user);
                for (int c = 1; c <= 6; c++) {
                    workspace.addCategory(new Category(c, "Category " + c));
                }
                for (Activity activity : generate(n, SEED)) {
                    workspace.addActivity(activity);
                }
                FileHandler files = new FileHandler(dir);
                files.saveWorkspace(workspace);
                int repeats = Math.max(1, 2_000 / n);
                Timing load = time(() -> {
                    Workspace loaded = new Workspace(user);
                    LoadReport report = new LoadReport();
                    try {
                        files.loadWorkspace(loaded, report);
                    } catch (IOException e) {
                        throw new UncheckedIOException(e);
                    }
                    if (report.hasWarnings() || loaded.getActivityCount() != n) {
                        throw new IllegalStateException("Benchmark data did not load cleanly: " + report.summary());
                    }
                    return loaded.getActivityCount();
                }, repeats);
                Timing save = time(() -> {
                    try {
                        files.saveActivities(workspace);
                    } catch (IOException e) {
                        throw new UncheckedIOException(e);
                    }
                    return 1;
                }, repeats);
                long bytes = Files.size(files.getUserDir(user.getUsername()).resolve("activities.csv"));
                md.append("| ").append(String.format(Locale.ROOT, "%,d", n)).append(" | ")
                        .append(String.format(Locale.ROOT, "%,.1f KB", bytes / 1024.0)).append(" | ")
                        .append(ms(load.median())).append(" | ").append(ms(save.median())).append(" |\n");
            }
        } finally {
            try (java.util.stream.Stream<Path> paths = Files.walk(dir)) {
                for (Path path : paths.sorted(Comparator.reverseOrder()).toList()) {
                    Files.deleteIfExists(path);
                }
            }
        }
    }

    private void header() {
        Runtime runtime = Runtime.getRuntime();
        md.append("# Performance results\n\n");
        md.append("Generated by `ant benchmark` (`test/momentum/tools/PerformanceBenchmark.java`) on ")
                .append(LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm")))
                .append(". All numbers below were measured in that run; re-running gives slightly different times ")
                .append("but the same comparison counts.\n\n");
        md.append("## Environment\n\n");
        md.append("- Java: ").append(System.getProperty("java.runtime.version")).append(" (")
                .append(System.getProperty("java.vendor")).append(")\n");
        md.append("- OS: ").append(System.getProperty("os.name")).append(' ').append(System.getProperty("os.version"))
                .append(" (").append(System.getProperty("os.arch")).append(")\n");
        String cpu = System.getenv("PROCESSOR_IDENTIFIER");
        if (cpu != null && !cpu.isBlank()) {
            md.append("- Processor: ").append(cpu).append('\n');
        }
        md.append("- Logical processors: ").append(runtime.availableProcessors()).append('\n');
        md.append("- Maximum heap: ").append(runtime.maxMemory() / (1024 * 1024)).append(" MB\n\n");
        md.append("## Method\n\n");
        md.append("- Data: generated activities (fixed random seed ").append(SEED)
                .append("), about 180 distinct titles and dates spread over two years, so searches meet duplicates.\n");
        md.append("- Warm-up: three untimed passes over all sizes first, so the JIT compiler has optimised the code.\n");
        md.append("- Timing: `System.nanoTime()`; each figure is the median of ").append(RUNS)
                .append(" measured runs. Small inputs are sorted many times per run and the time divided, so ")
                .append("each run is long enough to time reliably.\n");
        md.append("- Single-threaded, on a normal desktop with other programs open, so expect some noise.\n\n");
    }

    /** How many sorts per timed run, so a run lasts long enough to be measured reliably. */
    private static int repeats(int n) {
        return Math.max(1, 20_000 / n);
    }

    /** Times a piece of work: median, minimum and maximum milliseconds per repetition over RUNS runs. */
    private static Timing time(Supplier<Number> work, int repeats) {
        double[] runs = new double[RUNS];
        for (int r = 0; r < RUNS; r++) {
            long start = System.nanoTime();
            for (int i = 0; i < repeats; i++) {
                sink += work.get().longValue();
            }
            runs[r] = (System.nanoTime() - start) / 1_000_000.0 / repeats;
        }
        Arrays.sort(runs); // only used to find the median of the timings, not part of the measured work
        return new Timing(runs[RUNS / 2], runs[0], runs[RUNS - 1]);
    }

    /** Picks SEARCH_QUERIES keys of existing records, spread over the list. */
    private static <K> List<K> sampleKeys(List<Activity> data, java.util.function.Function<Activity, K> key) {
        Random random = new Random(SEED + data.size());
        List<K> keys = new ArrayList<>(SEARCH_QUERIES);
        for (int i = 0; i < SEARCH_QUERIES; i++) {
            keys.add(key.apply(data.get(random.nextInt(data.size()))));
        }
        return keys;
    }

    /** Total comparisons and total matches of the title searches (same algorithm as binarySearchByTitle). */
    private static long[] countTitleComparisons(List<Activity> sorted, List<String> titles) {
        AtomicLong count = new AtomicLong();
        Comparator<String> counting = (a, b) -> {
            count.incrementAndGet();
            return SearchUtil.TITLE_KEY_ORDER.compare(a, b);
        };
        long matches = 0;
        for (String title : titles) {
            matches += SearchUtil.binarySearchAll(sorted, title.trim(), SearchUtil.TITLE_KEY, counting).size();
        }
        return new long[] {count.get(), matches};
    }

    private static long[] countDateComparisons(List<Activity> sorted, List<LocalDate> dates) {
        AtomicLong count = new AtomicLong();
        Comparator<LocalDate> counting = (a, b) -> {
            count.incrementAndGet();
            return a.compareTo(b);
        };
        long matches = 0;
        for (LocalDate date : dates) {
            matches += SearchUtil.binarySearchAll(sorted, date, SearchUtil.DATE_KEY, counting).size();
        }
        return new long[] {count.get(), matches};
    }

    private static double log2(int n) {
        return Math.log(n) / Math.log(2);
    }

    private static String ms(double millis) {
        return String.format(Locale.ROOT, "%.3f ms", millis);
    }

    private static String us(double millis) {
        return String.format(Locale.ROOT, "%.2f", millis * 1000);
    }

    private static String ratio(double a, double b) {
        return b <= 0 ? "n/a" : String.format(Locale.ROOT, "%.1fx", a / b);
    }
}

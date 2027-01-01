package momentum.tools;

import java.io.IOException;
import java.lang.reflect.Method;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

import javax.xml.parsers.DocumentBuilderFactory;

import org.junit.jupiter.api.DisplayName;
import org.w3c.dom.Document;
import org.w3c.dom.Element;
import org.w3c.dom.NodeList;

import momentum.TestSpec;

/**
 * Development tool (run with {@code ant test-report}, which runs the tests first): turns the
 * JUnit XML report into the coursework test case table. The ID and description come from each
 * test's {@code @DisplayName}, the input data and expected output from its {@code @TestSpec},
 * and the actual output and Pass/Fail status from the result JUnit recorded in this run.
 */
public final class TestReportTool {

    /** Report sections, in the order they appear, keyed by the middle part of the test ID. */
    private static final Map<String, String> AREAS = new LinkedHashMap<>();

    static {
        AREAS.put("DS", "Data structures: ArrayList, HashSet and Stack (Workspace)");
        AREAS.put("ACT", "Activity CRUD, undo and queries (ActivityController)");
        AREAS.put("SORT", "Merge sort (SortUtil)");
        AREAS.put("SRCH", "Binary search and linear search (SearchUtil)");
        AREAS.put("QUE", "Recent activity Queue (RecentActivityQueue)");
        AREAS.put("GOAL", "Goals and LinkedList milestones (Goal, GoalController)");
        AREAS.put("CAT", "Categories (CategoryController)");
        AREAS.put("DASH", "Dashboard and Home statistics (DashboardController)");
        AREAS.put("AUTH", "Accounts and data separation (AuthController)");
        AREAS.put("VAL", "Validation and exceptions (Validator)");
        AREAS.put("FILE", "File persistence (FileHandler)");
        AREAS.put("CSV", "CSV format (CsvUtil)");
        AREAS.put("PWD", "Password hashing (PasswordUtil)");
        AREAS.put("ADM", "Administrator set-up and sign-in (AuthController, AuthorizationService)");
        AREAS.put("SEC", "Access control (AuthorizationService, AccessPolicy)");
        AREAS.put("USR", "User management (UserManagementController, AccountRegistry)");
        AREAS.put("REC", "Records and categories of all accounts (RecordManagementController, AdminData)");
        AREAS.put("OVR", "Overview statistics (AdminDashboardController)");
        AREAS.put("AUD", "Audit log (AuditLog, AuditController)");
        AREAS.put("BAK", "Backup (BackupController, DataBackup)");
        AREAS.put("MIG", "Account file upgrade and recovery (AccountRegistry, FileHandler)");
    }

    private record Row(String id, String description, String input, String expected, String actual, boolean pass) {

        String area() {
            return id.split("-")[1];
        }

        int number() {
            return Integer.parseInt(id.split("-")[2]);
        }
    }

    private TestReportTool() {
    }

    public static void main(String[] args) throws Exception {
        Path reportsDir = Path.of(args.length > 0 ? args[0] : "build/test-reports");
        Path output = Path.of(args.length > 1 ? args[1] : "docs/testing/automated-test-results.md");
        Path xml = reportsDir.resolve("TEST-junit-jupiter.xml");
        if (!Files.exists(xml)) {
            throw new IOException("No JUnit report at " + xml + ". Run 'ant test' first.");
        }
        Document document = DocumentBuilderFactory.newInstance().newDocumentBuilder().parse(xml.toFile());
        Element suite = document.getDocumentElement();
        List<Row> rows = readRows(suite);
        Files.createDirectories(output.toAbsolutePath().getParent());
        Files.writeString(output, render(suite, rows), StandardCharsets.UTF_8);
        long failed = rows.stream().filter(r -> !r.pass()).count();
        System.out.println("Wrote " + rows.size() + " test cases (" + failed + " failed) to " + output);
    }

    /** The declared test method with this name (test method names are unique in each class). */
    private static Method findTestMethod(Class<?> testClass, String name) throws NoSuchMethodException {
        for (Method method : testClass.getDeclaredMethods()) {
            if (method.getName().equals(name) && method.isAnnotationPresent(org.junit.jupiter.api.Test.class)) {
                return method;
            }
        }
        throw new NoSuchMethodException(testClass.getName() + "." + name);
    }

    private static List<Row> readRows(Element suite) throws Exception {
        List<Row> rows = new ArrayList<>();
        List<String> undocumented = new ArrayList<>();
        NodeList cases = suite.getElementsByTagName("testcase");
        for (int i = 0; i < cases.getLength(); i++) {
            Element testCase = (Element) cases.item(i);
            String className = testCase.getAttribute("classname");
            // JUnit writes "name()" or, for tests with parameters such as @TempDir, "name(Path)"
            String reported = testCase.getAttribute("name");
            String methodName = reported.contains("(") ? reported.substring(0, reported.indexOf('(')) : reported;
            Method method = findTestMethod(Class.forName(className), methodName);
            DisplayName displayName = method.getAnnotation(DisplayName.class);
            TestSpec spec = method.getAnnotation(TestSpec.class);
            if (displayName == null || spec == null || !displayName.value().startsWith("TC-")) {
                undocumented.add(className + "." + methodName);
                continue;
            }
            String[] parts = displayName.value().split(" ", 2);
            String time = String.format(Locale.ROOT, "%.3f s", Double.parseDouble(testCase.getAttribute("time")));
            String problem = firstProblem(testCase);
            boolean pass = problem == null;
            String actual = pass ? "As expected: every assertion passed (" + time + ")" : problem;
            rows.add(new Row(parts[0], parts[1], spec.input(), spec.expected(), actual, pass));
        }
        if (!undocumented.isEmpty()) {
            throw new IllegalStateException("Tests without a TC- display name or @TestSpec: " + undocumented);
        }
        rows.sort((a, b) -> {
            int area = Integer.compare(areaIndex(a.area()), areaIndex(b.area()));
            return area != 0 ? area : Integer.compare(a.number(), b.number());
        });
        return rows;
    }

    /** The failure, error or skip message of a test case, or null if it passed. */
    private static String firstProblem(Element testCase) {
        for (String tag : new String[] {"failure", "error", "skipped"}) {
            NodeList nodes = testCase.getElementsByTagName(tag);
            if (nodes.getLength() > 0) {
                Element node = (Element) nodes.item(0);
                String message = node.getAttribute("message");
                String label = tag.equals("skipped") ? "Skipped" : "Failed";
                return label + (message.isEmpty() ? "" : ": " + message);
            }
        }
        return null;
    }

    private static int areaIndex(String area) {
        int index = new ArrayList<>(AREAS.keySet()).indexOf(area);
        return index < 0 ? AREAS.size() : index;
    }

    private static String render(Element suite, List<Row> rows) {
        long passed = rows.stream().filter(Row::pass).count();
        StringBuilder md = new StringBuilder();
        md.append("# Automated test results\n\n");
        md.append("Generated by `ant test-report` (`test/momentum/tools/TestReportTool.java`) from the JUnit report ")
                .append("of the run started ").append(suite.getAttribute("timestamp").replace('T', ' '))
                .append(". Input data and expected output are written next to each test in its `@TestSpec`; ")
                .append("the actual output and Pass/Fail status are the results JUnit recorded in that run.\n\n");
        md.append("- Java: ").append(property(suite, "java.runtime.version")).append(" (")
                .append(property(suite, "java.vendor")).append(")\n");
        md.append("- OS: ").append(property(suite, "os.name")).append(' ').append(property(suite, "os.version"))
                .append("\n");
        md.append("- JUnit: ").append(rows.size()).append(" test cases, **").append(passed).append(" passed, ")
                .append(rows.size() - passed).append(" failed or skipped**\n\n");

        md.append("## Summary\n\n| Area | Tests | Passed |\n|---|---:|---:|\n");
        for (Map.Entry<String, String> area : AREAS.entrySet()) {
            long total = rows.stream().filter(r -> r.area().equals(area.getKey())).count();
            long ok = rows.stream().filter(r -> r.area().equals(area.getKey()) && r.pass()).count();
            if (total > 0) {
                md.append("| ").append(area.getValue()).append(" | ").append(total).append(" | ").append(ok)
                        .append(" |\n");
            }
        }
        for (Map.Entry<String, String> area : AREAS.entrySet()) {
            List<Row> section = rows.stream().filter(r -> r.area().equals(area.getKey())).toList();
            if (section.isEmpty()) {
                continue;
            }
            md.append("\n## ").append(area.getValue()).append("\n\n");
            md.append("| Test Case ID | Test Description | Input Data | Expected Output | Actual Output | Pass/Fail |\n");
            md.append("|---|---|---|---|---|---|\n");
            for (Row r : section) {
                md.append("| ").append(r.id()).append(" | ").append(cell(r.description())).append(" | ")
                        .append(cell(r.input())).append(" | ").append(cell(r.expected())).append(" | ")
                        .append(cell(r.actual())).append(" | ").append(r.pass() ? "Pass" : "**Fail**").append(" |\n");
            }
        }
        return md.toString();
    }

    private static String property(Element suite, String name) {
        NodeList properties = suite.getElementsByTagName("property");
        for (int i = 0; i < properties.getLength(); i++) {
            Element property = (Element) properties.item(i);
            if (name.equals(property.getAttribute("name"))) {
                return property.getAttribute("value");
            }
        }
        return "unknown";
    }

    private static String cell(String text) {
        return text.replace("|", "\\|").replace("\r", "").replace("\n", " ");
    }
}

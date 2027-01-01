package momentum.util;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import momentum.TestSpec;

class CsvUtilTest {

    @Test
    @DisplayName("TC-CSV-01 Commas, quotes, line breaks and Unicode survive a round trip")
    @TestSpec(input = "Rows with commas, quotes, LF and CRLF line breaks, Devanagari and accented text",
            expected = "Parsing the written CSV gives back the same rows")
    void roundTrip() throws Exception {
        List<List<String>> rows = List.of(
                List.of("1", "Read \"Clean Code\", ch. 2", "Line one\nLine two\r\nLine three"),
                List.of("2", "नमस्ते — café", ""),
                List.of("3", "  padded  ", "plain"));
        assertEquals(rows, CsvUtil.parse(CsvUtil.toCsv(rows)));
    }

    @Test
    @DisplayName("TC-CSV-02 Empty content gives no rows; blank lines are ignored")
    @TestSpec(input = "''; 'a,b' followed by blank lines and 'c,d'",
            expected = "No rows; two rows")
    void emptyAndBlank() throws Exception {
        assertTrue(CsvUtil.parse("").isEmpty());
        assertEquals(List.of(List.of("a", "b"), List.of("c", "d")), CsvUtil.parse("a,b\n\n\nc,d\n"));
    }

    @Test
    @DisplayName("TC-CSV-03 Windows line endings and a UTF-8 BOM are handled")
    @TestSpec(input = "UTF-8 BOM + 'id,name' CRLF '1,Fitness' CRLF",
            expected = "Two rows, BOM removed")
    void crlfAndBom() throws Exception {
        assertEquals(List.of(List.of("id", "name"), List.of("1", "Fitness")), CsvUtil.parse("\uFEFFid,name\r\n1,Fitness\r\n"));
    }

    @Test
    @DisplayName("TC-CSV-04 An unterminated quote raises CsvFormatException (an IOException)")
    @TestSpec(input = "'1,\"never closed' then '2,x'",
            expected = "CsvFormatException that reports line 1")
    void unterminatedQuote() {
        CsvFormatException e = assertThrows(CsvFormatException.class, () -> CsvUtil.parse("1,\"never closed\n2,x"));
        assertEquals(1, e.getLineNumber());
    }

    @Test
    @DisplayName("TC-CSV-05 Fields are quoted only when needed")
    @TestSpec(input = "'plain', 'a,b', 'say \"hi\"', null",
            expected = "plain; \"a,b\"; quotes doubled inside quotes; empty text")
    void escaping() {
        assertEquals("plain", CsvUtil.escape("plain"));
        assertEquals("\"a,b\"", CsvUtil.escape("a,b"));
        assertEquals("\"say \"\"hi\"\"\"", CsvUtil.escape("say \"hi\""));
        assertEquals("", CsvUtil.escape(null));
    }
}

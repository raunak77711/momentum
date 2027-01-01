package momentum;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * The input data and expected output of a test, written next to the test itself.
 * {@code ant test-report} reads it (together with the test's {@code @DisplayName} and the
 * actual JUnit result) to produce the test case table in docs/testing.
 */
@Retention(RetentionPolicy.RUNTIME)
@Target(ElementType.METHOD)
public @interface TestSpec {

    /** The data given to the code under test. */
    String input();

    /** What the test asserts should happen. */
    String expected();
}

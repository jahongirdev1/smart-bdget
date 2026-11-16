package kz.smartbudget.analytics;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.regex.Pattern;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;

/** The assignment forbids for/while in the aggregation layer; this guards it for every future edit. */
class NoLoopsInAnalyticsTest {

    private static final List<Path> GUARDED_PACKAGES = List.of(
            Path.of("src/main/java/kz/smartbudget/analytics"),
            Path.of("src/main/java/kz/smartbudget/filter"));
    private static final Pattern LOOP = Pattern.compile("\\b(for|while)\\s*\\(|\\bdo\\s*\\{");
    private static final Pattern COMMENTS_AND_STRINGS =
            Pattern.compile("/\\*.*?\\*/|//[^\\n]*|\"(\\\\.|[^\"\\\\])*\"", Pattern.DOTALL);

    private static List<Path> javaFiles(Path directory) throws IOException {
        if (!Files.exists(directory)) {
            return List.of();
        }
        try (Stream<Path> files = Files.walk(directory)) {
            return files.filter(path -> path.toString().endsWith(".java")).toList();
        }
    }

    private static String stripCommentsAndStrings(Path file) {
        try {
            return COMMENTS_AND_STRINGS.matcher(Files.readString(file)).replaceAll("");
        } catch (IOException e) {
            throw new IllegalStateException(e);
        }
    }

    @Test
    void guardedPackagesContainNoLoops() throws IOException {
        List<Path> offenders = GUARDED_PACKAGES.stream()
                .flatMap(directory -> {
                    try {
                        return javaFiles(directory).stream();
                    } catch (IOException e) {
                        throw new IllegalStateException(e);
                    }
                })
                .filter(file -> LOOP.matcher(stripCommentsAndStrings(file)).find())
                .toList();

        assertEquals(List.of(), offenders);
    }

    @Test
    void detectorFlagsLoopsAndIgnoresCommentsAndStrings() {
        assertFalse(LOOP.matcher(COMMENTS_AND_STRINGS.matcher(
                "// for (x) while (y)\nString s = \"for (a)\"; /* do { */ int z = 1;").replaceAll("")).find());
        assertEquals(true, LOOP.matcher("for (int i = 0; i < 3; i++) {}").find());
        assertEquals(true, LOOP.matcher("while (true) {}").find());
        assertEquals(true, LOOP.matcher("do { } while (x);").find());
    }
}

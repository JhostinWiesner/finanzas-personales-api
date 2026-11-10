package com.icesi.util;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Pattern;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

@DisplayName("RN-02: ningún servicio lee la hora del sistema por su cuenta")
class NoDirectClockUsageTest {

    private static final Path SERVICES = Path.of("src/main/java/com/icesi/service");
    private static final Pattern FORBIDDEN = Pattern.compile(
            "\\b(LocalDate|LocalDateTime|YearMonth|Instant|ZonedDateTime|OffsetDateTime)\\.now\\b|\\bZoneId\\.of\\b|\\bClock\\.system");

    @Test
    @DisplayName("RN-02: las clases de service/ usan BusinessClock y no LocalDate.now, YearMonth.now, Instant.now ni ZoneId.of")
    void servicesDoNotReadTheSystemClock() throws IOException {
        List<String> violations = new ArrayList<>();
        int scanned = 0;
        try (Stream<Path> files = Files.walk(SERVICES)) {
            for (Path file : files.filter(path -> path.toString().endsWith(".java")).toList()) {
                scanned++;
                List<String> lines = Files.readAllLines(file);
                for (int i = 0; i < lines.size(); i++) {
                    String line = lines.get(i).strip();
                    boolean comment = line.startsWith("//") || line.startsWith("*") || line.startsWith("/*");
                    if (!comment && FORBIDDEN.matcher(line).find()) {
                        violations.add(SERVICES.relativize(file) + ":" + (i + 1) + " -> " + line);
                    }
                }
            }
        }

        assertTrue(scanned > 0, "no se encontraron clases en " + SERVICES.toAbsolutePath() + ": la prueba pasaría en vacío");
        assertTrue(violations.isEmpty(),
                "Usa BusinessClock.today()/currentMonth() en vez de leer la hora del sistema:\n" + String.join("\n", violations));
    }

    @Test
    @DisplayName("RN-02: el patrón detecta las llamadas prohibidas y deja pasar BusinessClock")
    void patternDetectsForbiddenCalls() {
        assertTrue(FORBIDDEN.matcher("var today = LocalDate.now();").find());
        assertTrue(FORBIDDEN.matcher("LocalDate.now(ZoneId.of(\"America/Bogota\"))").find());
        assertTrue(FORBIDDEN.matcher("YearMonth.now(zone)").find());
        assertTrue(FORBIDDEN.matcher("Instant.now()").find());
        assertFalse(FORBIDDEN.matcher("var today = clock.today();").find());
        assertFalse(FORBIDDEN.matcher("YearMonth period = clock.currentMonth();").find());
    }
}

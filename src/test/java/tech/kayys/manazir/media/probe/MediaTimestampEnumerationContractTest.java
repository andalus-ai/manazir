package tech.kayys.manazir.media.probe;

import static org.junit.jupiter.api.Assertions.*;

import java.net.URI;
import java.time.Duration;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import tech.kayys.manazir.media.time.MediaTimestamp;
import tech.kayys.manazir.media.time.RationalTimeBase;

class MediaTimestampEnumerationContractTest {
    private static final RationalTimeBase TB = RationalTimeBase.of(1, 90_000);

    @Test
    void requestRequiresValidStreamAndFiniteResourceBudgets() {
        URI source = URI.create("file:///media/sample.mkv");
        assertThrows(IllegalArgumentException.class, () ->
                new MediaTimestampEnumerationRequest(source, -1, MediaTimestampKind.PACKET, TB,
                        Duration.ofSeconds(2), 10, 4096));
        assertThrows(IllegalArgumentException.class, () ->
                new MediaTimestampEnumerationRequest(source, 0, MediaTimestampKind.PACKET, TB,
                        Duration.ZERO, 10, 4096));
        assertThrows(IllegalArgumentException.class, () ->
                new MediaTimestampEnumerationRequest(source, 0, MediaTimestampKind.PACKET, TB,
                        Duration.ofSeconds(2), 100_001, 4096));
        assertThrows(IllegalArgumentException.class, () ->
                new MediaTimestampEnumerationRequest(source, 0, MediaTimestampKind.DECODED_FRAME, TB,
                        Duration.ofSeconds(2), 10, 0));
    }

    @Test
    void preservesNegativePtsAndDistinctDecodeTimestamp() {
        var entry = new MediaTimestampEntry(0,
                Optional.of(new MediaTimestamp(-900, TB)),
                Optional.of(new MediaTimestamp(-1800, TB)),
                Optional.of(new MediaTimestamp(3000, TB)), true);
        assertEquals(-900, entry.presentationTimestamp().orElseThrow().ticks());
        assertEquals(-1800, entry.decodeTimestamp().orElseThrow().ticks());
        assertTrue(entry.keyFrame());
    }

    @Test
    void rejectsTimestampValuesWithDifferentClocks() {
        var other = RationalTimeBase.of(1, 1_000);
        assertThrows(IllegalArgumentException.class, () -> new MediaTimestampEntry(0,
                Optional.of(new MediaTimestamp(1, TB)),
                Optional.of(new MediaTimestamp(1, other)), Optional.empty(), false));
        assertThrows(IllegalArgumentException.class, () -> new MediaTimestampEntry(0,
                Optional.empty(), Optional.empty(), Optional.empty(), false));
    }

    @Test
    void resultRequiresMonotonicOrdinalsAndOneStreamTimeBase() {
        URI source = URI.create("file:///media/sample.mkv");
        var first = new MediaTimestampEntry(0, Optional.of(new MediaTimestamp(0, TB)),
                Optional.empty(), Optional.empty(), true);
        var second = new MediaTimestampEntry(1, Optional.of(new MediaTimestamp(3000, TB)),
                Optional.empty(), Optional.empty(), false);
        var result = new MediaTimestampEnumerationResult(source, "fixture", 2,
                MediaTimestampKind.DECODED_FRAME, TB, List.of(first, second));
        assertEquals(List.of(0L, 1L), result.entries().stream().map(MediaTimestampEntry::ordinal).toList());
        assertThrows(IllegalArgumentException.class, () -> new MediaTimestampEnumerationResult(
                source, "fixture", 2, MediaTimestampKind.DECODED_FRAME, TB, List.of(second, first)));
        assertThrows(IllegalArgumentException.class, () -> new MediaTimestampEnumerationResult(
                source, "fixture", 2, MediaTimestampKind.DECODED_FRAME, TB,
                List.of(new MediaTimestampEntry(0, Optional.of(new MediaTimestamp(1, otherTimeBase())),
                        Optional.empty(), Optional.empty(), false))));
    }

    @Test
    void copiesEntryListAndRejectsDuplicateOrdinals() {
        var entries = new java.util.ArrayList<MediaTimestampEntry>();
        entries.add(new MediaTimestampEntry(0, Optional.of(new MediaTimestamp(0, TB)),
                Optional.empty(), Optional.empty(), false));
        var result = new MediaTimestampEnumerationResult(URI.create("file:///a.mp4"), "fixture",
                0, MediaTimestampKind.PACKET, TB, entries);
        entries.clear();
        assertEquals(1, result.entries().size());
        var duplicate = List.of(
                new MediaTimestampEntry(0, Optional.of(new MediaTimestamp(0, TB)), Optional.empty(), Optional.empty(), false),
                new MediaTimestampEntry(0, Optional.of(new MediaTimestamp(1, TB)), Optional.empty(), Optional.empty(), false));
        assertThrows(IllegalArgumentException.class, () -> new MediaTimestampEnumerationResult(
                URI.create("file:///a.mp4"), "fixture", 0, MediaTimestampKind.PACKET, TB, duplicate));
        var nonZeroStart = List.of(new MediaTimestampEntry(1, Optional.of(new MediaTimestamp(1, TB)), Optional.empty(), Optional.empty(), false));
        assertThrows(IllegalArgumentException.class, () -> new MediaTimestampEnumerationResult(
                URI.create("file:///a.mp4"), "fixture", 0, MediaTimestampKind.PACKET, TB, nonZeroStart));
    }

    @Test
    void exposesStructuredFailureCodes() {
        var error = new MediaTimestampEnumerationException(
                MediaTimestampEnumerationException.Code.RESOURCE_LIMIT,
                Optional.of("ffprobe-process"), "timestamp enumeration exceeded its budget");
        assertEquals(MediaTimestampEnumerationException.Code.RESOURCE_LIMIT, error.code());
        assertEquals("ffprobe-process", error.backendId().orElseThrow());
    }

    private static RationalTimeBase otherTimeBase() {
        return RationalTimeBase.of(1, 1_000);
    }
}

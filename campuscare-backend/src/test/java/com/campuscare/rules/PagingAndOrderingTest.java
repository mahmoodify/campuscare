package com.campuscare.rules;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.campuscare.domain.Priority;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;

class PagingAndOrderingTest {

    record Row(String id, Priority priority, Instant createdAt) {}

    private static final Instant T0 = Instant.parse("2026-12-01T10:00:00Z");

    private static List<Row> rows() {
        return new ArrayList<>(List.of(
                new Row("a", Priority.MEDIUM, T0.plusSeconds(60)),
                new Row("b", Priority.HIGH, T0),
                new Row("c", Priority.LOW, T0.plusSeconds(120)),
                new Row("d", Priority.HIGH, T0.plusSeconds(180))));
    }

    private static List<String> ids(String sort) {
        List<Row> list = rows();
        list.sort(ReportOrdering.comparator(sort, Row::priority, Row::createdAt));
        return list.stream().map(Row::id).toList();
    }

    @Test
    void defaultIsNewestFirst() {
        assertEquals(List.of("d", "c", "a", "b"), ids(null));
        assertEquals(List.of("d", "c", "a", "b"), ids("-createdAt"));
    }

    @Test
    void oldestFirst() {
        assertEquals(List.of("b", "a", "c", "d"), ids("createdAt"));
    }

    @Test
    void highestPriorityFirstWithNewestFirstOnTies() {
        assertEquals(List.of("d", "b", "a", "c"), ids("-priority"));
    }

    @Test
    void lowestPriorityFirst() {
        assertEquals(List.of("c", "a", "d", "b"), ids("priority"));
    }

    @Test
    void validatesSortValues() {
        assertTrue(ReportOrdering.isValid(null));
        assertTrue(ReportOrdering.isValid("-priority"));
        assertFalse(ReportOrdering.isValid("status"));
        assertFalse(ReportOrdering.isValid("-"));
    }

    @Test
    void pagingClampsAndSlices() {
        List<Integer> all = new ArrayList<>();
        for (int i = 1; i <= 25; i++) all.add(i);

        PageSlice<Integer> first = Paging.slice(all, null, null);
        assertEquals(10, first.items().size());
        assertEquals(25, first.total());
        assertEquals(1, first.page());
        assertEquals(10, first.perPage());

        PageSlice<Integer> last = Paging.slice(all, 3, 10);
        assertEquals(List.of(21, 22, 23, 24, 25), last.items());

        assertTrue(Paging.slice(all, 9, 10).items().isEmpty());
        assertEquals(100, Paging.slice(all, 1, 5000).perPage());
        assertEquals(1, Paging.slice(all, 1, 0).perPage());
        assertEquals(1, Paging.slice(all, -4, 10).page());
    }
}

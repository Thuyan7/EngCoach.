package com.engcoach.attempts;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

import javax.sql.DataSource;
import java.sql.Connection;
import java.sql.DatabaseMetaData;
import java.sql.ResultSet;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * P7.3 / finding R7: the columns the history, progress and resume queries filter
 * on must be indexed. Reads the real schema Hibernate created for the test database.
 */
@SpringBootTest
class AttemptIndexesTest {

    @Autowired
    private DataSource dataSource;

    /** Column lists (lower case, in index order) of every index on the table. */
    private List<List<String>> indexColumns(String table) throws Exception {
        try (Connection connection = dataSource.getConnection()) {
            DatabaseMetaData meta = connection.getMetaData();
            Map<String, Map<Integer, String>> byIndex = new TreeMap<>();
            for (String name : List.of(table.toUpperCase(), table.toLowerCase())) {
                try (ResultSet rs = meta.getIndexInfo(null, null, name, false, false)) {
                    while (rs.next()) {
                        String indexName = rs.getString("INDEX_NAME");
                        if (indexName == null) {
                            continue;
                        }
                        byIndex.computeIfAbsent(indexName, key -> new TreeMap<>())
                                .put((int) rs.getShort("ORDINAL_POSITION"), rs.getString("COLUMN_NAME").toLowerCase());
                    }
                }
            }
            List<List<String>> result = new ArrayList<>();
            byIndex.values().forEach(columns -> result.add(new ArrayList<>(columns.values())));
            return result;
        }
    }

    private static boolean hasIndexStartingWith(List<List<String>> indexes, List<String> prefix) {
        return indexes.stream().anyMatch(columns ->
                columns.size() >= prefix.size() && columns.subList(0, prefix.size()).equals(prefix));
    }

    @Test
    void attempts_haveAnIndexStartingWithUserIdAndStatus() throws Exception {
        List<List<String>> indexes = indexColumns("attempts");

        assertTrue(hasIndexStartingWith(indexes, List.of("user_id", "status")),
                "attempts needs an index on (user_id, status); found " + indexes);
    }

    // Invariant: answers are looked up by attempt_id; the unique (attempt_id, question_id)
    // index added for R6 already serves that, so no extra index is required.
    @Test
    void answers_lookupByAttemptId_isServedByAnIndex() throws Exception {
        List<List<String>> indexes = indexColumns("answers");

        assertTrue(hasIndexStartingWith(indexes, List.of("attempt_id")),
                "answers needs an index that starts with attempt_id; found " + indexes);
    }
}

package com.iturtle.integration.jpa;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Map;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.jdbc.core.JdbcTemplate;

/**
 * 감사자 · 대상 없이 파일 정보만 더한 업로드 기록 상위 클래스(StorageTimeEntity, SoftDeleteStorageEntity)의 매핑을 검증한다.
 */
@SpringBootTest(classes = StorageTimeEntityIntegrationTest.TestApplication.class)
class StorageTimeEntityIntegrationTest {

    @Autowired
    private TestTimeFileRepository timeFileRepository;

    @Autowired
    private TestSoftDeleteFileRepository softDeleteFileRepository;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @AfterEach
    void tearDown() {
        timeFileRepository.deleteAll();
        jdbcTemplate.update("delete from test_soft_delete_file");
    }

    @Test
    void timesAndFileInfoFilled() {
        TestTimeFile file = timeFileRepository.saveAndFlush(new TestTimeFile("files/a.png"));

        assertNotNull(file.getCreatedAt());
        assertNotNull(file.getUpdatedAt());
        assertEquals("files/a.png", file.getStorageKey());
        assertEquals("image/png", file.getContentType());
        assertEquals(10, file.getSizeBytes());
    }

    @Test
    void columnNameOverriddenAndTargetAttachedLater() {
        TestTimeFile file = timeFileRepository.saveAndFlush(new TestTimeFile("files/b.png"));
        file.attachTo(7L);
        timeFileRepository.saveAndFlush(file);

        Map<String, Object> row = jdbcTemplate.queryForMap("select object_key, owner_id from test_time_file");
        assertEquals("files/b.png", row.get("OBJECT_KEY"));
        assertEquals(7L, ((Number) row.get("OWNER_ID")).longValue());
    }

    @Test
    void storageKeyUnique() {
        timeFileRepository.saveAndFlush(new TestTimeFile("files/dup.png"));

        assertThrows(DataIntegrityViolationException.class,
                () -> timeFileRepository.saveAndFlush(new TestTimeFile("files/dup.png")));
    }

    @Test
    void softDeletedFileHiddenAndDeleterKeptByUser() {
        TestSoftDeleteFile file = softDeleteFileRepository.saveAndFlush(new TestSoftDeleteFile("docs/a.pdf"));
        file.deleteBy(3L);
        softDeleteFileRepository.saveAndFlush(file);

        assertTrue(softDeleteFileRepository.findById(file.getId()).isEmpty());
        Map<String, Object> row = jdbcTemplate.queryForMap("select deleted_at, deleted_by, content_type from test_soft_delete_file");
        assertNotNull(row.get("DELETED_AT"));
        assertEquals(3L, ((Number) row.get("DELETED_BY")).longValue());
        assertEquals("application/pdf", row.get("CONTENT_TYPE"));
    }

    @SpringBootApplication
    static class TestApplication {
    }
}

package com.smartpolice.it;

import com.fasterxml.jackson.databind.JsonNode;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;

import java.util.List;
import java.util.Map;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * 预警处置闭环的集成测试。
 *
 * <p>重点是三件事：状态机只允许合法流转、承办与复核必须分离、
 * 并发下同一流转只有一个请求成功（靠 {@code WHERE id = ? AND status = 期望状态} 的条件更新）。</p>
 */
class WarningFlowIntegrationTest extends AbstractIntegrationTest {

    private static final String MARK = "it-warn";
    /** 城东派出所（部门 2）：officer01(3)、officer02(4) 都在这里 */
    private static final Long DEPT = 2L;
    private static final Long OFFICER01 = 3L;
    private static final Long OFFICER02 = 4L;

    private Long recordId;
    private int seq;

    @BeforeEach
    void insertRecord() {
        recordId = insertRecord(DEPT);
    }

    @AfterEach
    void cleanUp() {
        jdbc.update("DELETE FROM warn_handle_log WHERE record_id IN (SELECT id FROM warn_record WHERE create_by = ?)", MARK);
        jdbc.update("DELETE FROM warn_record WHERE create_by = ?", MARK);
    }

    private Long insertRecord(Long deptId) {
        String code = "IT-WARN-" + (++seq) + "-" + System.nanoTime();
        jdbc.update("""
                INSERT INTO warn_record (code, title, level, status, dedup_key, dept_id, create_by)
                VALUES (?, '集成测试预警', 'HIGH', 'PENDING', ?, ?, ?)
                """, code, code, deptId, MARK);
        return jdbc.queryForObject("SELECT id FROM warn_record WHERE code = ?", Long.class, code);
    }

    private String status() {
        return jdbc.queryForObject("SELECT status FROM warn_record WHERE id = ?", String.class, recordId);
    }

    @Test
    @DisplayName("完整闭环：派发 → 接单 → 提交复核 → 复核通过 → 关闭，每一步都留下流水")
    void shouldWalkThroughWholeFlow() {
        String admin = login("admin");
        String officer = login("officer01");

        assertThat(post("/warnings/records/" + recordId + "/assign",
                Map.of("assigneeId", OFFICER01, "note", "派给张磊"), admin).getStatusCode())
                .isEqualTo(HttpStatus.OK);
        assertThat(status()).isEqualTo("ASSIGNED");

        assertThat(post("/warnings/records/" + recordId + "/handle",
                Map.of("note", "已到场核查"), officer).getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(status()).isEqualTo("PROCESSING");

        assertThat(post("/warnings/records/" + recordId + "/submit-review",
                Map.of("note", "处置完成，请复核"), officer).getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(status()).isEqualTo("REVIEWING");

        // 复核必须由非承办人的责任部门人员（或管理员）完成
        assertThat(post("/warnings/records/" + recordId + "/review",
                Map.of("approved", true, "note", "复核通过"), admin).getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(status()).isEqualTo("RESOLVED");

        assertThat(post("/warnings/records/" + recordId + "/close",
                Map.of("note", "归档"), admin).getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(status()).isEqualTo("CLOSED");

        // 每次流转写一条流水，按时间升序
        JsonNode logs = get("/warnings/records/" + recordId, admin).getBody().path("data").path("handleLogs");
        assertThat(logs.size()).isEqualTo(5);
        List<String> actions = new java.util.ArrayList<>();
        logs.forEach(log -> actions.add(log.path("action").asText()));
        assertThat(actions).containsExactly("ASSIGN", "HANDLE", "SUBMIT_REVIEW", "REVIEW_PASS", "CLOSE");
    }

    @Test
    @DisplayName("非法流转被拒绝：未派发不能接单，已解决不能再派发")
    void shouldRejectIllegalTransition() {
        String admin = login("admin");
        String officer = login("officer01");

        // PENDING 直接接单
        ResponseEntity<JsonNode> skipped = post("/warnings/records/" + recordId + "/handle",
                Map.of("note", "跳过派发"), officer);
        assertThat(skipped.getBody().path("code").asInt()).isEqualTo(1003);
        assertThat(status()).isEqualTo("PENDING");

        // 正常派发并处理到 RESOLVED
        post("/warnings/records/" + recordId + "/assign", Map.of("assigneeId", OFFICER01), admin);
        post("/warnings/records/" + recordId + "/handle", Map.of("note", "处理"), officer);
        post("/warnings/records/" + recordId + "/submit-review", Map.of("note", "提交"), officer);
        post("/warnings/records/" + recordId + "/review", Map.of("approved", true), admin);

        ResponseEntity<JsonNode> reassign = post("/warnings/records/" + recordId + "/assign",
                Map.of("assigneeId", OFFICER02), admin);
        assertThat(reassign.getBody().path("code").asInt()).isEqualTo(1003);
        assertThat(status()).isEqualTo("RESOLVED");
    }

    @Test
    @DisplayName("复核退回：状态回到处理中，可由承办人重新提交")
    void shouldSupportReviewRejection() {
        String admin = login("admin");
        String officer = login("officer01");

        post("/warnings/records/" + recordId + "/assign", Map.of("assigneeId", OFFICER01), admin);
        post("/warnings/records/" + recordId + "/handle", Map.of("note", "处理"), officer);
        post("/warnings/records/" + recordId + "/submit-review", Map.of("note", "提交"), officer);

        assertThat(post("/warnings/records/" + recordId + "/review",
                Map.of("approved", false, "note", "证据不足，退回补充"), admin).getStatusCode())
                .isEqualTo(HttpStatus.OK);
        assertThat(status()).isEqualTo("PROCESSING");

        assertThat(post("/warnings/records/" + recordId + "/submit-review",
                Map.of("note", "补充后重新提交"), officer).getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(status()).isEqualTo("REVIEWING");
    }

    @Test
    @DisplayName("职责分离：非承办人不能接单，承办人不能自己复核")
    void shouldSeparateDuty() {
        String admin = login("admin");
        String officer01 = login("officer01");
        String officer02 = login("officer02");

        post("/warnings/records/" + recordId + "/assign", Map.of("assigneeId", OFFICER01), admin);

        // 同部门的另一个人不是承办人
        ResponseEntity<JsonNode> notAssignee = post("/warnings/records/" + recordId + "/handle",
                Map.of("note", "抢单"), officer02);
        assertThat(notAssignee.getStatusCode()).isEqualTo(HttpStatus.FORBIDDEN);
        assertThat(status()).isEqualTo("ASSIGNED");

        post("/warnings/records/" + recordId + "/handle", Map.of("note", "处理"), officer01);
        post("/warnings/records/" + recordId + "/submit-review", Map.of("note", "提交"), officer01);

        // 承办人自己复核
        ResponseEntity<JsonNode> selfReview = post("/warnings/records/" + recordId + "/review",
                Map.of("approved", true), officer01);
        assertThat(selfReview.getStatusCode()).isEqualTo(HttpStatus.FORBIDDEN);
        assertThat(status()).isEqualTo("REVIEWING");
    }

    @Test
    @DisplayName("派发校验：承办人必须属于责任部门且账号正常")
    void shouldValidateAssignee() {
        String admin = login("admin");

        // officer03 属于城西派出所（部门 3），不是责任部门
        ResponseEntity<JsonNode> wrongDept = post("/warnings/records/" + recordId + "/assign",
                Map.of("assigneeId", 8L), admin);
        assertThat(wrongDept.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
        assertThat(status()).isEqualTo("PENDING");
    }

    @Test
    @DisplayName("数据范围：其他部门的仅本人范围用户看不到这条预警")
    void shouldHideRecordFromOtherDept() {
        String admin = login("admin");
        post("/warnings/records/" + recordId + "/assign", Map.of("assigneeId", OFFICER01), admin);

        // officer03 是城西派出所的仅本人范围用户
        String outsider = login("officer03");
        assertThat(get("/warnings/records/" + recordId, outsider).getStatusCode()).isEqualTo(HttpStatus.FORBIDDEN);
    }

    @Test
    @DisplayName("并发派发：两个请求同时流转，只有一个成功")
    void shouldAllowOnlyOneConcurrentTransition() throws Exception {
        String admin = login("admin");
        int threads = 2;
        CountDownLatch start = new CountDownLatch(1);
        AtomicInteger success = new AtomicInteger();
        AtomicInteger conflict = new AtomicInteger();
        ExecutorService pool = Executors.newFixedThreadPool(threads);
        try {
            for (int i = 0; i < threads; i++) {
                pool.submit(() -> {
                    try {
                        start.await();
                        ResponseEntity<JsonNode> response = post("/warnings/records/" + recordId + "/assign",
                                Map.of("assigneeId", OFFICER01, "note", "并发派发"), admin);
                        if (response.getStatusCode() == HttpStatus.OK) {
                            success.incrementAndGet();
                        } else if (response.getBody().path("code").asInt() == 1003) {
                            conflict.incrementAndGet();
                        }
                    } catch (InterruptedException e) {
                        Thread.currentThread().interrupt();
                    }
                });
            }
            start.countDown();
            pool.shutdown();
            assertThat(pool.awaitTermination(30, TimeUnit.SECONDS)).isTrue();
        } finally {
            pool.shutdownNow();
        }

        assertThat(success.get()).isEqualTo(1);
        assertThat(conflict.get()).isEqualTo(1);
        assertThat(status()).isEqualTo("ASSIGNED");
        // 只有一条派发流水，没有因为并发写重复
        List<Integer> logs = jdbc.queryForList(
                "SELECT COUNT(1) FROM warn_handle_log WHERE record_id = ? AND action = 'ASSIGN'",
                Integer.class, recordId);
        assertThat(logs.get(0)).isEqualTo(1);
    }
}

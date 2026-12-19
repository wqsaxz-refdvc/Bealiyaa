package com.smartpolice.it;

import com.fasterxml.jackson.databind.JsonNode;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * 五种数据范围的集成测试：列表在 SQL 层过滤，按 ID 访问在服务层后置校验。
 *
 * <p>这两道防线必须口径一致，否则就会出现「列表里看不到，但知道 ID 就能读写」的越权。
 * 这里用真实 MySQL 验证，是因为拦截器是在 SQL 解析阶段改写语句的——只有真库才能证明
 * 追加的条件确实生效、别名没写错、汇总表上的维度也没漏。</p>
 */
class DataScopeIntegrationTest extends AbstractIntegrationTest {

    private static final String MARK = "it-scope";
    private static final String PREFIX = "IT-SCOPE-";

    private Long mine;        // 城东派出所（2），承办人 officer01（3）
    private Long colleague;   // 城东派出所（2），承办人 officer02（4）
    private Long otherDept;   // 城西派出所（3），承办人 officer03（8）
    private Long unassigned;  // 指挥中心（9），无承办人

    @BeforeEach
    void insertAlarms() {
        mine = insertAlarm(PREFIX + "A", 2L, 3L);
        colleague = insertAlarm(PREFIX + "B", 2L, 4L);
        otherDept = insertAlarm(PREFIX + "C", 3L, 8L);
        unassigned = insertAlarm(PREFIX + "D", 9L, null);
    }

    @AfterEach
    void cleanUp() {
        jdbc.update("DELETE FROM biz_alarm WHERE create_by = ?", MARK);
    }

    private Long insertAlarm(String code, Long deptId, Long handleUserId) {
        jdbc.update("""
                INSERT INTO biz_alarm (code, title, alarm_type, alarm_time, address, source,
                                       dept_id, handle_user_id, create_by)
                SELECT ?, '集成测试警情', di.value, NOW(), '集成测试地址', 'PHONE_110', ?, ?, ?
                FROM sys_dict_item di
                JOIN sys_dict_type d ON d.id = di.dict_type_id
                WHERE d.code = 'ALARM_TYPE' AND di.status = '0'
                ORDER BY di.sort_order
                LIMIT 1
                """, code, deptId, handleUserId, MARK);
        return jdbc.queryForObject("SELECT id FROM biz_alarm WHERE code = ?", Long.class, code);
    }

    /** 当前登录人列表里能看到的本次测试数据编号 */
    private List<String> visibleCodes(String token) {
        JsonNode records = get("/alarms?pageNum=1&pageSize=100", token).getBody().path("data").path("records");
        List<String> codes = new ArrayList<>();
        records.forEach(record -> {
            String code = record.path("code").asText();
            if (code.startsWith(PREFIX)) {
                codes.add(code);
            }
        });
        return codes;
    }

    @Test
    @DisplayName("范围 1（全部）：普通角色 analyst 能看到所有部门的数据")
    void shouldSeeEverythingForFullScope() {
        String token = login("analyst01");

        assertThat(visibleCodes(token)).containsExactlyInAnyOrder(
                PREFIX + "A", PREFIX + "B", PREFIX + "C", PREFIX + "D");
        assertThat(get("/alarms/" + otherDept, token).getStatusCode()).isEqualTo(HttpStatus.OK);
    }

    @Test
    @DisplayName("范围 4（仅本人）：列表只含本人承办，跨部门与同部门他人记录都拿不到")
    void shouldOnlySeeOwnRecordsForSelfScope() {
        String token = login("officer01");

        assertThat(visibleCodes(token)).containsExactly(PREFIX + "A");
        assertThat(get("/alarms/" + mine, token).getStatusCode()).isEqualTo(HttpStatus.OK);

        ResponseEntity<JsonNode> sameDeptOtherHandler = get("/alarms/" + colleague, token);
        assertThat(sameDeptOtherHandler.getStatusCode()).isEqualTo(HttpStatus.FORBIDDEN);
        assertThat(sameDeptOtherHandler.getBody().path("code").asInt()).isEqualTo(403);

        // 其他部门：先被部门边界拦下
        assertThat(get("/alarms/" + otherDept, token).getStatusCode()).isEqualTo(HttpStatus.FORBIDDEN);
        // 未派警的记录没有承办人，仅本人范围同样不可见
        assertThat(get("/alarms/" + unassigned, token).getStatusCode()).isEqualTo(HttpStatus.FORBIDDEN);
    }

    @Test
    @DisplayName("范围 3（本部门及下级）：能看到本部门所有人的记录")
    void shouldSeeWholeDeptForSubDeptScope() {
        String token = login("cd_director");

        assertThat(visibleCodes(token)).containsExactlyInAnyOrder(PREFIX + "A", PREFIX + "B");
        assertThat(get("/alarms/" + colleague, token).getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(get("/alarms/" + otherDept, token).getStatusCode()).isEqualTo(HttpStatus.FORBIDDEN);
    }

    @Test
    @DisplayName("越权写操作同样被拦：修改、删除、处警他人的记录都返回 403")
    void shouldRejectWriteOnOthersRecords() {
        String token = login("officer01");

        Map<String, Object> update = Map.of(
                "title", "越权修改",
                "alarmType", "SECURITY",
                "alarmTime", "2026-01-01 10:00:00",
                "address", "越权地址");
        assertThat(put("/alarms/" + colleague, update, token).getStatusCode()).isEqualTo(HttpStatus.FORBIDDEN);
        assertThat(delete("/alarms/" + colleague, token).getStatusCode()).isEqualTo(HttpStatus.FORBIDDEN);
        assertThat(post("/alarms/" + colleague + "/handle",
                Map.of("handleResult", "越权处警", "close", false), token).getStatusCode())
                .isEqualTo(HttpStatus.FORBIDDEN);

        // 记录没有被改动
        assertThat(jdbc.queryForObject("SELECT title FROM biz_alarm WHERE id = ?", String.class, colleague))
                .isEqualTo("集成测试警情");
        assertThat(jdbc.queryForObject("SELECT status FROM biz_alarm WHERE id = ?", String.class, colleague))
                .isEqualTo("PENDING");
    }

    @Test
    @DisplayName("新增时指定其他部门会被拒绝，部门只能落在自己的数据范围内")
    void shouldRejectCreateIntoOtherDept() {
        String token = login("officer01");

        Map<String, Object> create = Map.of(
                "title", "越权新增",
                "alarmType", "SECURITY",
                "alarmTime", "2026-01-01 10:00:00",
                "address", "越权地址",
                "deptId", 3);
        ResponseEntity<JsonNode> response = post("/alarms", create, token);
        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.FORBIDDEN);
        assertThat(jdbc.queryForObject("SELECT COUNT(1) FROM biz_alarm WHERE title = '越权新增'", Integer.class))
                .isZero();
    }

    @Test
    @DisplayName("按钮级权限与数据范围是两套校验：审批员不能新增，办案民警不能删除")
    void shouldEnforceButtonPermissions() {
        // 审批员有 alarm:query 但没有 alarm:add
        String auditor = login("auditor01");
        Map<String, Object> create = Map.of(
                "title", "审批员越权新增",
                "alarmType", "SECURITY",
                "alarmTime", "2026-01-01 10:00:00",
                "address", "测试地址");
        assertThat(post("/alarms", create, auditor).getStatusCode()).isEqualTo(HttpStatus.FORBIDDEN);

        // 办案民警有 alarm:edit 但没有 alarm:delete，即使记录是自己承办的也删不掉
        String officer = login("officer01");
        assertThat(delete("/alarms/" + mine, officer).getStatusCode()).isEqualTo(HttpStatus.FORBIDDEN);
        assertThat(jdbc.queryForObject("SELECT COUNT(1) FROM biz_alarm WHERE id = ?", Integer.class, mine)).isEqualTo(1);
    }
}

package com.smartpolice.it;

import com.fasterxml.jackson.databind.JsonNode;
import com.smartpolice.analysis.service.AlarmDimStatRefresher;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * 驾驶舱统计的集成测试：预聚合表与明细一致、缓存按数据范围隔离、缓存命中不回源。
 *
 * <p>驾驶舱的 6 条警情聚合读的是 {@code stat_alarm_dim} 预计算表，这里直接和明细表对账——
 * 预聚合最容易出的错就是口径漂移（少算一个维度、漏掉 del_flag），而这种错在页面上看不出来，
 * 只有拿明细 SQL 对一遍才能发现。</p>
 */
class DashboardIntegrationTest extends AbstractIntegrationTest {

    private static final String MARK = "it-dash";

    @Autowired
    private AlarmDimStatRefresher dimStatRefresher;

    @BeforeEach
    void insertAlarms() {
        // 城东（部门 2）：officer01 承办 2 条、officer02 承办 1 条；城西（部门 3）：officer03 承办 1 条
        insertAlarm("IT-DASH-1", 2L, 3L, 0, "PENDING");
        insertAlarm("IT-DASH-2", 2L, 3L, 1, "CLOSED");
        insertAlarm("IT-DASH-3", 2L, 4L, 0, "PENDING");
        insertAlarm("IT-DASH-4", 3L, 8L, 1, "PENDING");
        dimStatRefresher.refresh();
        clearStatsCache();
    }

    @AfterEach
    void cleanUp() {
        jdbc.update("DELETE FROM biz_alarm WHERE create_by = ?", MARK);
        dimStatRefresher.refresh();
        clearStatsCache();
    }

    /** typeRank：从字典里按排序取第几个 ALARM_TYPE，用两种类型验证分布 */
    private void insertAlarm(String code, Long deptId, Long handler, int typeRank, String status) {
        jdbc.update("""
                INSERT INTO biz_alarm (code, title, alarm_type, alarm_time, address, source,
                                       dept_id, handle_user_id, status, create_by)
                SELECT ?, '集成测试警情',
                       (SELECT di.value FROM sys_dict_item di
                        JOIN sys_dict_type d ON d.id = di.dict_type_id
                        WHERE d.code = 'ALARM_TYPE' AND di.status = '0'
                        ORDER BY di.sort_order LIMIT 1 OFFSET ?),
                       NOW(), '集成测试地址', 'PHONE_110', ?, ?, ?, ?
                """, code, typeRank, deptId, handler, status, MARK);
    }

    private void clearStatsCache() {
        Set<String> keys = redis.keys("cache:dashboard:*");
        if (keys != null && !keys.isEmpty()) {
            redis.delete(keys);
        }
    }

    private JsonNode overview(String token) {
        return get("/dashboard/overview", token).getBody().path("data");
    }

    private long countAlarms() {
        return jdbc.queryForObject("SELECT COUNT(1) FROM biz_alarm WHERE del_flag = 0", Long.class);
    }

    private Map<String, Long> typeDistFromDb() {
        Map<String, Long> result = new LinkedHashMap<>();
        jdbc.queryForList("SELECT alarm_type, COUNT(1) AS cnt FROM biz_alarm WHERE del_flag = 0 GROUP BY alarm_type")
                .forEach(row -> result.put((String) row.get("alarm_type"), ((Number) row.get("cnt")).longValue()));
        return result;
    }

    @Test
    @DisplayName("预聚合与明细一致：总量、待处理、类型分布逐项对账")
    void shouldMatchDetailTable() {
        String token = login("admin");
        JsonNode data = overview(token);

        assertThat(data.path("totalAlarms").asLong()).isEqualTo(countAlarms());
        assertThat(data.path("pendingAlarms").asLong()).isEqualTo(
                jdbc.queryForObject("SELECT COUNT(1) FROM biz_alarm WHERE del_flag = 0 AND status = 'PENDING'", Long.class));

        Map<String, Long> fromApi = new LinkedHashMap<>();
        data.path("alarmTypeDist").forEach(item ->
                fromApi.put(item.path("name").asText(), item.path("value").asLong()));
        assertThat(fromApi).isEqualTo(typeDistFromDb());

        // 预聚合表已经重算过，响应里带「数据截至」时间
        assertThat(data.path("statUpdatedAt").isMissingNode()).isFalse();
        assertThat(data.path("statUpdatedAt").asText()).isNotBlank();
    }

    @Test
    @DisplayName("缓存按数据范围签名隔离：全局与仅本人各用各的键，数字互不串")
    void shouldIsolateCacheByDataScope() {
        String analyst = login("analyst01");
        String officer = login("officer01");

        long all = overview(analyst).path("totalAlarms").asLong();
        long own = overview(officer).path("totalAlarms").asLong();

        assertThat(all).isEqualTo(countAlarms());
        assertThat(own).isEqualTo(jdbc.queryForObject(
                "SELECT COUNT(1) FROM biz_alarm WHERE del_flag = 0 AND handle_user_id = 3", Long.class));
        assertThat(own).isLessThan(all);

        // 两个范围各自的缓存键都在，谁也没读到谁的
        assertThat(redis.hasKey("cache:dashboard:overview:ALL")).isTrue();
        assertThat(redis.hasKey("cache:dashboard:overview:U3")).isTrue();
    }

    @Test
    @DisplayName("缓存命中不回源：明细清空后仍返回旧数字，清缓存后才回源")
    void shouldServeFromCacheUntilCleared() {
        String token = login("admin");
        long before = overview(token).path("totalAlarms").asLong();
        assertThat(before).isEqualTo(countAlarms());

        // 直接把明细删干净并重算汇总表，模拟「数据变了但缓存没过期」
        jdbc.update("DELETE FROM biz_alarm WHERE create_by = ?", MARK);
        dimStatRefresher.refresh();

        assertThat(overview(token).path("totalAlarms").asLong()).isEqualTo(before);

        clearStatsCache();
        assertThat(overview(token).path("totalAlarms").asLong()).isEqualTo(countAlarms());
    }

    @Test
    @DisplayName("汇总表为空时同步补算，不会把 0 写进缓存")
    void shouldRecomputeWhenStatTableEmpty() {
        String token = login("admin");
        jdbc.update("DELETE FROM stat_alarm_dim");
        clearStatsCache();

        JsonNode data = overview(token);
        assertThat(data.path("totalAlarms").asLong()).isEqualTo(countAlarms());
        assertThat(jdbc.queryForObject("SELECT COUNT(1) FROM stat_alarm_dim", Long.class)).isPositive();
    }

    @Test
    @DisplayName("重算幂等：连续重算两次，汇总表行数与维度组合数一致")
    void shouldBeIdempotentOnRefresh() {
        long expected = jdbc.queryForObject("""
                SELECT COUNT(1) FROM (
                    SELECT dept_id, handle_user_id, alarm_type, status, source
                    FROM biz_alarm WHERE del_flag = 0
                    GROUP BY dept_id, handle_user_id, alarm_type, status, source
                ) t
                """, Long.class);

        assertThat(dimStatRefresher.refresh()).isTrue();
        long first = jdbc.queryForObject("SELECT COUNT(1) FROM stat_alarm_dim", Long.class);
        assertThat(dimStatRefresher.refresh()).isTrue();
        long second = jdbc.queryForObject("SELECT COUNT(1) FROM stat_alarm_dim", Long.class);

        assertThat(first).isEqualTo(expected);
        assertThat(second).isEqualTo(expected);
    }

    @Test
    @DisplayName("同一秒内连续重算 20 次全部成功（回归：DATETIME 秒级精度会让旧行删不干净）")
    void shouldRefreshRepeatedlyWithinSameSecond() {
        for (int i = 0; i < 20; i++) {
            assertThat(dimStatRefresher.refresh())
                    .as("第 %d 次重算失败", i + 1)
                    .isTrue();
        }
        assertThat(jdbc.queryForObject("SELECT COUNT(1) FROM stat_alarm_dim", Long.class)).isPositive();
    }

    @Test
    @DisplayName("统计接口同样受数据权限约束：仅本人范围只统计本人承办的警情")
    void shouldApplyDataScopeToStats() {
        String officer = login("officer01");
        JsonNode data = overview(officer);

        assertThat(data.path("totalAlarms").asLong()).isEqualTo(2L);
        assertThat(data.path("pendingAlarms").asLong()).isEqualTo(1L);
        assertThat(get("/dashboard/overview", officer).getStatusCode()).isEqualTo(HttpStatus.OK);
    }
}

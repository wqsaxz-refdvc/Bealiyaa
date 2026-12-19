package com.smartpolice.it;

import com.fasterxml.jackson.databind.JsonNode;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * 应用启动自检：容器、Flyway 迁移、Redis、数据库连接都正常时健康检查才是 UP。
 * 这条用例同时保证「集成测试环境本身可用」，环境坏了会第一时间在这里失败。
 */
class HealthCheckIntegrationTest extends AbstractIntegrationTest {

    @Test
    @DisplayName("健康检查返回 UP，说明 Flyway 迁移与 MySQL / Redis 连接都正常")
    void shouldReportUp() {
        ResponseEntity<JsonNode> response = get("/actuator/health", null);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(response.getBody().path("status").asText()).isEqualTo("UP");
    }
}

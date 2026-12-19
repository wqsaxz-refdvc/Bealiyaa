package com.smartpolice.it;

import com.fasterxml.jackson.databind.JsonNode;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.client.TestRestTemplate;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.testcontainers.containers.GenericContainer;
import org.testcontainers.containers.MySQLContainer;
import org.testcontainers.utility.DockerImageName;

import java.util.Locale;
import java.util.Map;
import java.util.Set;

/**
 * 集成测试基类：用 Testcontainers 起真实的 MySQL 8 与 Redis 7，再跑完整的 Spring 上下文。
 *
 * <p>为什么不 mock：数据权限拦截器要改写 SQL、Flyway 迁移要建表、限流与令牌轮换要靠 Redis 的 Lua 脚本，
 * 这几样只有真库真缓存才测得出来——mock 掉之后测试通过也说明不了线上行为。</p>
 *
 * <p>容器在静态块里启动一次，整个 JVM 内的所有测试类共用，Spring 上下文也因此能命中缓存
 * （连接串不变，缓存键就不变），避免每个类都重新启动一遍应用。</p>
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@ActiveProfiles("test")
public abstract class AbstractIntegrationTest {

    /** 种子数据里所有账号的初始密码（见 V2__seed_data.sql） */
    protected static final String SEED_PASSWORD = "123456";

    private static final MySQLContainer<?> MYSQL = new MySQLContainer<>(DockerImageName.parse("mysql:8.0.36"))
            .withDatabaseName("smart_police")
            .withUsername("root")
            .withPassword("it-test")
            // 与应用连接串里的 serverTimezone=Asia/Shanghai 对齐，避免 NOW() 与 Java 时间差 8 小时
            .withCommand("--character-set-server=utf8mb4",
                    "--collation-server=utf8mb4_0900_ai_ci",
                    "--default-time-zone=+08:00");

    private static final GenericContainer<?> REDIS =
            new GenericContainer<>(DockerImageName.parse("redis:7.2-alpine")).withExposedPorts(6379);

    static {
        MYSQL.start();
        REDIS.start();
    }

    @DynamicPropertySource
    static void registerProperties(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", () -> MYSQL.getJdbcUrl()
                + "?useUnicode=true&characterEncoding=utf8&serverTimezone=Asia/Shanghai"
                + "&useSSL=false&allowPublicKeyRetrieval=true&rewriteBatchedStatements=true");
        registry.add("spring.datasource.username", MYSQL::getUsername);
        registry.add("spring.datasource.password", MYSQL::getPassword);
        registry.add("spring.data.redis.host", REDIS::getHost);
        registry.add("spring.data.redis.port", () -> REDIS.getMappedPort(6379));
    }

    @Autowired
    protected TestRestTemplate rest;

    @Autowired
    protected StringRedisTemplate redis;

    @Autowired
    protected JdbcTemplate jdbc;

    /** 清掉某账号的登录失败计数，避免锁定用例污染同一容器里的其它测试类 */
    protected void clearLoginFail(String username) {
        redis.delete("auth:fail:" + username.toLowerCase(Locale.ROOT));
    }

    /**
     * 应用上下文路径是 /api，但 RANDOM_PORT 下的 TestRestTemplate 已经把 context-path 算进根地址，
     * 这里直接返回原路径即可，再拼一次会变成 /api/api/...
     */
    protected String path(String uri) {
        return uri;
    }

    protected ResponseEntity<JsonNode> get(String uri, String token) {
        return exchange(HttpMethod.GET, uri, null, token);
    }

    protected ResponseEntity<JsonNode> post(String uri, Object body, String token) {
        return exchange(HttpMethod.POST, uri, body, token);
    }

    protected ResponseEntity<JsonNode> put(String uri, Object body, String token) {
        return exchange(HttpMethod.PUT, uri, body, token);
    }

    protected ResponseEntity<JsonNode> delete(String uri, String token) {
        return exchange(HttpMethod.DELETE, uri, null, token);
    }

    private ResponseEntity<JsonNode> exchange(HttpMethod method, String uri, Object body, String token) {
        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_JSON);
        if (token != null) {
            headers.setBearerAuth(token);
        }
        return rest.exchange(path(uri), method, new HttpEntity<>(body, headers), JsonNode.class);
    }

    /**
     * 登录并返回访问令牌。
     * <p>登录接口带 IP 维度限流（10 次/60 秒），测试里反复登录会撞上限流，
     * 所以每次登录前清掉限流计数——限流本身另有专门的用例覆盖。</p>
     */
    protected String login(String username) {
        return login(username, SEED_PASSWORD);
    }

    protected String login(String username, String password) {
        ResponseEntity<JsonNode> response = postLogin(username, password);
        JsonNode data = response.getBody() == null ? null : response.getBody().path("data");
        if (data == null || data.path("accessToken").isMissingNode()) {
            throw new IllegalStateException("登录失败: " + response.getStatusCode() + " " + response.getBody());
        }
        return data.path("accessToken").asText();
    }

    /** 直接发登录请求并返回原始响应（用于断言失败、锁定、限流等异常分支） */
    protected ResponseEntity<JsonNode> postLogin(String username, String password) {
        clearLoginRateLimit();
        return post("/auth/login", Map.of("username", username, "password", password), null);
    }

    protected void clearLoginRateLimit() {
        Set<String> keys = redis.keys("limit:auth:login:*");
        if (keys != null && !keys.isEmpty()) {
            redis.delete(keys);
        }
    }
}

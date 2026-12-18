package com.smartpolice.common.config;

import com.fasterxml.jackson.annotation.JsonAutoDetect;
import com.fasterxml.jackson.annotation.JsonTypeInfo;
import com.fasterxml.jackson.annotation.PropertyAccessor;
import com.fasterxml.jackson.databind.DeserializationFeature;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.SerializationFeature;
import com.fasterxml.jackson.databind.jsontype.BasicPolymorphicTypeValidator;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.data.redis.connection.RedisConnectionFactory;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.data.redis.serializer.GenericJackson2JsonRedisSerializer;
import org.springframework.data.redis.serializer.StringRedisSerializer;

/**
 * Redis 序列化配置。
 *
 * <p>键统一用字符串序列化，便于在 redis-cli 中直接查看；
 * 值用 JSON 序列化并携带类型信息，支持存取任意对象。</p>
 *
 * <p>多态反序列化用 {@link BasicPolymorphicTypeValidator} 白名单限制可反序列化的包，
 * 避免攻击者通过构造带类型信息的 JSON 触发任意类实例化。</p>
 */
@Configuration
public class RedisConfig {

    @Bean
    public RedisTemplate<String, Object> redisTemplate(RedisConnectionFactory connectionFactory) {
        ObjectMapper mapper = new ObjectMapper();
        mapper.registerModule(new JavaTimeModule());
        mapper.disable(SerializationFeature.WRITE_DATES_AS_TIMESTAMPS);
        // 会话结构升级后，旧数据里多出来的字段不应导致反序列化失败
        mapper.disable(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES);
        mapper.setVisibility(PropertyAccessor.ALL, JsonAutoDetect.Visibility.ANY);
        mapper.activateDefaultTyping(
                // 白名单只放行实际会写入 Redis 的包，避免放开 java.* 后攻击者可借 Redis 数据触发任意类实例化：
                // - com.smartpolice.：业务对象（LoginUser、WarnRule、DashboardVO 等非 final 类会带类型信息）
                // - java.util.：集合与 map（ArrayList、LinkedHashSet、LinkedHashMap 等）
                // - java.time.：时间类型（LocalDateTime 等）
                // - java.math.：BigDecimal 非 final，WarnRule.threshold、DashboardVO 增长率等金额/比率字段
                //   写入时会带类型信息，不放行会导致缓存第二次命中反序列化失败（500）
                BasicPolymorphicTypeValidator.builder()
                        .allowIfSubType("com.smartpolice.")
                        .allowIfSubType("java.util.")
                        .allowIfSubType("java.time.")
                        .allowIfSubType("java.math.")
                        .build(),
                ObjectMapper.DefaultTyping.NON_FINAL,
                // 必须用 WRAPPER_ARRAY：As.PROPERTY 无法给根级数组/集合附加类型信息，
                // 读取时会因缺少类型 ID 而反序列化失败
                JsonTypeInfo.As.WRAPPER_ARRAY);

        GenericJackson2JsonRedisSerializer valueSerializer = new GenericJackson2JsonRedisSerializer(mapper);

        RedisTemplate<String, Object> template = new RedisTemplate<>();
        template.setConnectionFactory(connectionFactory);
        template.setKeySerializer(StringRedisSerializer.UTF_8);
        template.setHashKeySerializer(StringRedisSerializer.UTF_8);
        template.setValueSerializer(valueSerializer);
        template.setHashValueSerializer(valueSerializer);
        template.afterPropertiesSet();
        return template;
    }
}

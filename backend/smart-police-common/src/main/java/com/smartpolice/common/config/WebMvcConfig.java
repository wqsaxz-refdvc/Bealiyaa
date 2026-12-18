package com.smartpolice.common.config;

import org.springframework.context.annotation.Configuration;
import org.springframework.core.convert.converter.Converter;
import org.springframework.format.FormatterRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.List;

/**
 * Web MVC 参数绑定扩展。
 *
 * <p>查询参数里的时间格式不统一是前后端联调最常见的 400 来源：有的前端组件给
 * {@code 2026-12-19 00:00:00}（空格分隔），有的给 ISO 的 {@code 2026-12-19T00:00:00}，
 * Spring 默认只认 ISO。这里统一放宽为「常见写法都能绑上」，业务模块不必各自写转换器。</p>
 *
 * <p>注意：字段上显式标了 {@code @DateTimeFormat} 的仍以注解为准，本配置只兜底未标注的字段。</p>
 */
@Configuration
public class WebMvcConfig implements WebMvcConfigurer {

    private static final List<DateTimeFormatter> DATE_TIME_FORMATTERS = List.of(
            DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss"),
            DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm"),
            DateTimeFormatter.ISO_LOCAL_DATE_TIME
    );

    private static final List<DateTimeFormatter> DATE_FORMATTERS = List.of(
            DateTimeFormatter.ofPattern("yyyy-MM-dd"),
            DateTimeFormatter.ofPattern("yyyy/MM/dd")
    );

    @Override
    public void addFormatters(FormatterRegistry registry) {
        registry.addConverter(new StringToLocalDateTimeConverter());
        registry.addConverter(new StringToLocalDateConverter());
    }

    /**
     * 字符串转 LocalDateTime。空串返回 null（未传参数）；只给日期时按当天 00:00:00 处理。
     */
    static class StringToLocalDateTimeConverter implements Converter<String, LocalDateTime> {

        @Override
        public LocalDateTime convert(String source) {
            String text = source == null ? null : source.trim();
            if (text == null || text.isEmpty()) {
                return null;
            }
            for (DateTimeFormatter formatter : DATE_TIME_FORMATTERS) {
                try {
                    return LocalDateTime.parse(text, formatter);
                } catch (DateTimeParseException ignored) {
                    // 换下一种格式继续尝试
                }
            }
            for (DateTimeFormatter formatter : DATE_FORMATTERS) {
                try {
                    return LocalDate.parse(text, formatter).atStartOfDay();
                } catch (DateTimeParseException ignored) {
                    // 换下一种格式继续尝试
                }
            }
            throw new IllegalArgumentException("无法解析的时间参数: " + text);
        }
    }

    static class StringToLocalDateConverter implements Converter<String, LocalDate> {

        @Override
        public LocalDate convert(String source) {
            String text = source == null ? null : source.trim();
            if (text == null || text.isEmpty()) {
                return null;
            }
            for (DateTimeFormatter formatter : DATE_FORMATTERS) {
                try {
                    return LocalDate.parse(text, formatter);
                } catch (DateTimeParseException ignored) {
                    // 换下一种格式继续尝试
                }
            }
            // 兼容带时间的输入，取其日期部分
            return new StringToLocalDateTimeConverter().convert(text).toLocalDate();
        }
    }
}

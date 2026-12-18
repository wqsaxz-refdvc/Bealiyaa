package com.smartpolice.common.serializer;

import com.fasterxml.jackson.core.JsonGenerator;
import com.fasterxml.jackson.databind.BeanProperty;
import com.fasterxml.jackson.databind.JsonSerializer;
import com.fasterxml.jackson.databind.SerializerProvider;
import com.fasterxml.jackson.databind.ser.ContextualSerializer;
import com.smartpolice.common.annotation.Sensitive;
import com.smartpolice.common.enums.SensitiveType;
import com.smartpolice.common.security.SecurityUtils;

import java.io.IOException;

/**
 * 敏感字段序列化器。
 * <p>序列化时读取当前登录人的权限：拥有指定权限（如 {@code person:sensitive}）输出明文，
 * 否则输出掩码。脱敏发生在出参阶段，数据库中保存的始终是密文。</p>
 */
public class SensitiveSerializer extends JsonSerializer<String> implements ContextualSerializer {

    private final SensitiveType type;
    private final String permission;

    public SensitiveSerializer() {
        this(null, null);
    }

    public SensitiveSerializer(SensitiveType type, String permission) {
        this.type = type;
        this.permission = permission;
    }

    @Override
    public void serialize(String value, JsonGenerator gen, SerializerProvider serializers) throws IOException {
        if (value == null) {
            gen.writeNull();
            return;
        }
        boolean canSeePlain = permission != null && !permission.isBlank() && SecurityUtils.hasPermi(permission);
        gen.writeString(canSeePlain ? value : SensitiveType.mask(type, value));
    }

    @Override
    public JsonSerializer<?> createContextual(SerializerProvider prov, BeanProperty property) {
        if (property != null) {
            Sensitive annotation = property.getAnnotation(Sensitive.class);
            if (annotation != null) {
                return new SensitiveSerializer(annotation.type(), annotation.permission());
            }
        }
        return this;
    }
}

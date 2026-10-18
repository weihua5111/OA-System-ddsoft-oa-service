package org.flowengine.admin.web.support;

import com.fasterxml.jackson.core.JsonGenerator;
import com.fasterxml.jackson.databind.JsonSerializer;
import com.fasterxml.jackson.databind.SerializerProvider;
import org.flowengine.common.core.utils.DesensitizedUtils;

import java.io.IOException;

/**
 * 手机号/电话脱敏序列化器：保留前 3 后 4，中间掩码。
 * 仅用于响应序列化，不影响服务层内部读取明文。
 */
public class PhoneMaskSerializer extends JsonSerializer<String> {

    @Override
    public void serialize(String value, JsonGenerator gen, SerializerProvider serializers) throws IOException {
        if (value == null || value.isBlank()) {
            gen.writeString(value);
            return;
        }
        gen.writeString(DesensitizedUtils.mask(value, 3, 4, 4));
    }
}

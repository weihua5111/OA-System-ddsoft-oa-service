package org.flowengine.admin.web.support;

import com.fasterxml.jackson.core.JsonGenerator;
import com.fasterxml.jackson.databind.JsonSerializer;
import com.fasterxml.jackson.databind.SerializerProvider;
import org.flowengine.common.core.utils.DesensitizedUtils;

import java.io.IOException;

/**
 * 身份证号脱敏序列化器：保留前 6 后 2，中间掩码。
 */
public class IdCardMaskSerializer extends JsonSerializer<String> {

    @Override
    public void serialize(String value, JsonGenerator gen, SerializerProvider serializers) throws IOException {
        if (value == null || value.isBlank()) {
            gen.writeString(value);
            return;
        }
        gen.writeString(DesensitizedUtils.mask(value, 6, 2, 8));
    }
}

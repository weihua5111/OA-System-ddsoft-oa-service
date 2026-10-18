package org.flowengine.admin.web.support;

import com.fasterxml.jackson.core.JsonGenerator;
import com.fasterxml.jackson.databind.JsonSerializer;
import com.fasterxml.jackson.databind.SerializerProvider;

import java.io.IOException;

/**
 * 邮箱脱敏序列化器：仅保留首字符与域名，本地名其余掩码（如 a***@163.com）。
 * 仅用于响应序列化，不影响服务层内部读取明文。
 */
public class EmailMaskSerializer extends JsonSerializer<String> {

    @Override
    public void serialize(String value, JsonGenerator gen, SerializerProvider serializers) throws IOException {
        if (value == null || value.isBlank()) {
            gen.writeString(value);
            return;
        }
        int at = value.indexOf('@');
        if (at <= 0 || at == value.length() - 1) {
            gen.writeString(value);
            return;
        }
        String local = value.substring(0, at);
        String domain = value.substring(at);
        String maskedLocal = local.charAt(0) + "***";
        gen.writeString(maskedLocal + domain);
    }
}

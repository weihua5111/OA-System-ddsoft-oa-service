package org.flowengine.crm.domain.support;

import tools.jackson.core.JacksonException;
import tools.jackson.core.JsonGenerator;
import tools.jackson.databind.SerializationContext;
import tools.jackson.databind.ValueSerializer;

/**
 * CRM 标志位序列化器：把库里的 {@code char(1)} 标志（'0'/'1'）输出成 JSON boolean。
 *
 * 20261026-chenweihua（契约附录 A.2）：
 * <p>标志位在 JSON 侧必须是 boolean，不能是字符串 '0'/'1'。
 * 因为 JS 里 {@code '0'} 是 <b>truthy</b> —— 前端写 {@code if (row.isPublic)} 时，
 * '0'（未删/非公海）与 '1' 会被同样判为真，导致「公海客户」筛选把所有客户都算进去。
 * 这类 bug 在界面上表现为「筛选没生效」，但后端返回的数据完全正确，极难定位。
 *
 * <p><b>必须用 Jackson 3（tools.jackson）的 API</b>：本项目是 Spring Boot 4.x，
 * HTTP 响应的 JSON 序列化走 Jackson 3，Jackson 2（com.fasterxml.jackson.databind）
 * 的 {@code @JsonSerialize} 注解<b>会被完全忽略</b> —— 注解不报错、不警告，
 * 只是静默不生效，标志位于是原样输出 "0"/"1"，问题要等到联调看响应体才发现。
 *
 * <p>领域层允许用 Jackson 注解（ArchUnit R3 只禁 MyBatis-Plus）。
 */
public final class CrmFlagSerializer extends ValueSerializer<String> {

    @Override
    public Class<?> handledType() {
        return String.class;
    }

    @Override
    public void serialize(String value, JsonGenerator gen, SerializationContext provider) throws JacksonException {
        gen.writeBoolean("1".equals(value));
    }
}

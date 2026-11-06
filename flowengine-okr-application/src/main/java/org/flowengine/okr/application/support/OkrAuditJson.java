package org.flowengine.okr.application.support;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.SerializationFeature;
import com.fasterxml.jackson.databind.json.JsonMapper;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;

/**
 * OKR 审计快照的 JSON 编解码（留痕表 jsonb 列的唯一序列化出口）。
 *
 * <p>20261106-chenweihua：抽成独立类而不是留在 OkrChangeRecorder 里，因为有<b>两个</b>使用方，
 * 且它们的使用方向相反：
 * ①{@code OkrChangeRecorder} 把 Java 值<b>编码</b>成 jsonb 文本；
 * ②{@code ChangeLogApplicationService} 对手动补记接口送进来的文本做<b>合法性校验</b>。
 * 而留痕器依赖留痕服务（调用它的 record 落库），留痕服务不可能反向依赖留痕器——
 * 编解码逻辑放在任何一方都会造成循环依赖，第三方的常量类是唯一没有环的位置。
 *
 * <p><b>为什么不用 JsonUtils / 全局 ObjectMapper</b>：全局那颗是给浏览器配的，
 * flowengine-server 开着 {@code write-numbers-as-strings=true} 防 JS 精度丢失——照它编码，
 * 审计里的 0.6 会变成字符串 {@code "0.6"}，历史数据的口径被一个前端开关牵着走；
 * 且 JsonUtils 取 bean 走 SpringUtils，无 Spring 上下文即抛异常，而留痕写在业务写事务里，
 * 序列化器一旦依赖上下文，单测就必须在容器里跑（违反「单测不连真实库/容器」）。
 *
 * <p>JavaTimeModule + 关闭时间戳：LocalDate 存成 {@code "2026-01-01"}。
 * 默认的 {@code [2026,1,1]} 数组既不可读，也无法在变更页直接展示。
 */
public final class OkrAuditJson {

    private static final ObjectMapper MAPPER = JsonMapper.builder()
            .addModule(new JavaTimeModule())
            .disable(SerializationFeature.WRITE_DATES_AS_TIMESTAMPS)
            .build();

    private OkrAuditJson() {
    }

    /**
     * 值 → JSON 文本。
     *
     * <p>不降级成 toString：toString 出来的不是 JSON，写库时才由 PostgreSQL 报错，
     * 而报错位置离真正的原因（某个字段序列化不了）隔了一整条链路。
     */
    public static String encode(Object value) {
        try {
            return MAPPER.writeValueAsString(value);
        } catch (JsonProcessingException e) {
            throw new IllegalStateException("OKR 留痕序列化失败：" + value.getClass().getName(), e);
        }
    }

    /**
     * 文本是否是一个合法的 JSON 值（对象、数组、标量、null 都算）。
     *
     * <p>用 readTree 而不是 startsWith('{')：jsonb 接受 {@code 8500}、{@code "文本"}、
     * {@code true} 这类标量，留痕的字段级前后值大多就是标量，只放行对象会把它们全判死。
     */
    public static boolean isValid(String json) {
        if (json == null || json.isBlank()) {
            return false;
        }
        try {
            MAPPER.readTree(json);
            return true;
        } catch (JsonProcessingException e) {
            return false;
        }
    }
}

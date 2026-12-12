package org.flowengine.workflow.web.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.flowengine.workflow.application.workflow.dto.ExternalConfigSaveDTO;
import org.flowengine.workflow.infrastructure.workflow.persistence.ExternalConfigPO;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.lang.annotation.Annotation;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.TreeSet;

import static org.flowengine.workflow.web.controller.ControllerContractSupport.prodStyleMapper;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * ExternalConfigPO ↔ ExternalConfigSaveDTO JSON 契约等价锁定（wfapi1，op1 同口径）。
 *
 * <p>锁五件事：
 * ① 实例字段名→类型映射逐字相等（含顺序）；
 * ② Jackson 注解集相等（两侧均无注解，@JsonFormat/@JsonSerialize 等语义零差异）；
 * ③ 生产语义 Jackson 2（yyyy-MM-dd HH:mm:ss + Number→String）与默认 ObjectMapper
 *    下全字段填充实例的序列化 JSON 树逐字相等（字段集差分=0）；
 * ④ 同一 JSON 反序列化回两侧后再序列化仍逐字相等（getter 级等价）；
 * ⑤ 生产语义 Jackson 3（Spring Boot 4 HTTP 实际使用的映射器）下 JSON 树逐字相等。
 *
 * <p>infrastructure 仅以 test scope 进入本模块（主源码零引用，M3 只数主源码字节码边）。
 */
@Tag("dev")
@DisplayName("外部配置 PO 与 DTO 的 JSON 契约等价")
class ExternalConfigPoDtoJsonEquivalenceTest {

    private static final LocalDateTime T1 = LocalDateTime.of(2026, 12, 12, 10, 0, 0);
    private static final LocalDateTime T2 = LocalDateTime.of(2026, 12, 13, 11, 0, 0);

    private static void populate(ExternalConfigPO e) {
        e.setConfigId("cfg-1");
        e.setExternalSystem("sysA");
        e.setApiKey("ak");
        e.setSecretKey("sk");
        e.setCallbackUrl("http://cb");
        e.setAuthType("api_key");
        e.setAllowedProcIds("[\"p1\"]");
        e.setEnabled(1);
        e.setStatus(2);
        e.setDescription("desc");
        e.setDelFlag(0);
        e.setCreateTime(T1);
        e.setUpdateTime(T2);
        e.setCreateBy("u1");
        e.setUpdateBy("u2");
    }

    private static void populate(ExternalConfigSaveDTO e) {
        e.setConfigId("cfg-1");
        e.setExternalSystem("sysA");
        e.setApiKey("ak");
        e.setSecretKey("sk");
        e.setCallbackUrl("http://cb");
        e.setAuthType("api_key");
        e.setAllowedProcIds("[\"p1\"]");
        e.setEnabled(1);
        e.setStatus(2);
        e.setDescription("desc");
        e.setDelFlag(0);
        e.setCreateTime(T1);
        e.setUpdateTime(T2);
        e.setCreateBy("u1");
        e.setUpdateBy("u2");
    }

    @Test
    @DisplayName("外部配置：PO 与 DTO 字段集/注解/双映射器 JSON 逐字等价")
    void 外部配置PO与DTO的JSON契约等价() throws Exception {
        ExternalConfigPO po = new ExternalConfigPO();
        ExternalConfigSaveDTO dto = new ExternalConfigSaveDTO();
        populate(po);
        populate(dto);
        assertJsonEquivalent(po, dto);
    }

    @Test
    @DisplayName("外部配置：全 null 空实例两侧 JSON 字段集一致（无额外默认值字段）")
    void 外部配置空实例JSON等价() throws Exception {
        assertJsonEquivalent(new ExternalConfigPO(), new ExternalConfigSaveDTO());
    }

    // ==================== 等价判定 ====================

    private static void assertJsonEquivalent(Object po, Object dto) throws Exception {
        // ① 实例字段名→类型映射（含声明顺序）逐字相等
        assertEquals(instanceFields(po.getClass()), instanceFields(dto.getClass()),
                "实例字段集差分必须为 0");

        // ② Jackson 注解集相等（两侧均应为空：无 @JsonFormat/@JsonSerialize 等语义差异）
        TreeSet<String> poJackson = jacksonAnnotations(po.getClass());
        TreeSet<String> dtoJackson = jacksonAnnotations(dto.getClass());
        assertTrue(poJackson.isEmpty(), "PO 不应携带 Jackson 注解: " + poJackson);
        assertEquals(poJackson, dtoJackson, "Jackson 注解语义必须等价");

        // 空实例（全 null）JSON 树相等：锁住无额外默认值字段
        ObjectMapper plain = new ObjectMapper()
                .registerModule(new com.fasterxml.jackson.datatype.jsr310.JavaTimeModule());
        assertEquals(plain.readTree(plain.writeValueAsString(po.getClass().getDeclaredConstructor().newInstance())),
                plain.readTree(plain.writeValueAsString(dto.getClass().getDeclaredConstructor().newInstance())),
                "空实例 JSON 字段集必须一致");

        // ③ 全字段填充：默认与生产语义 Jackson 2 序列化 JSON 树逐字相等
        assertEquals(plain.readTree(plain.writeValueAsString(po)),
                plain.readTree(plain.writeValueAsString(dto)),
                "默认 ObjectMapper 下 JSON 必须逐字等价");
        ObjectMapper prod2 = prodStyleMapper();
        String prodJson = prod2.writeValueAsString(po);
        assertEquals(prod2.readTree(prodJson), prod2.readTree(prod2.writeValueAsString(dto)),
                "生产语义 Jackson 2 下 JSON 必须逐字等价");

        // ④ 同一 JSON 反序列化回两侧后再序列化仍逐字相等（getter 级等价）
        Object poBack = prod2.readValue(prodJson, po.getClass());
        Object dtoBack = prod2.readValue(prodJson, dto.getClass());
        assertEquals(prod2.readTree(prod2.writeValueAsString(poBack)),
                prod2.readTree(prod2.writeValueAsString(dtoBack)),
                "反序列化往返后 JSON 必须逐字等价");

        // ⑤ 生产语义 Jackson 3（Spring Boot 4 HTTP 实际映射器）JSON 树逐字相等
        tools.jackson.databind.json.JsonMapper prod3 = prodStyleJackson3();
        assertEquals(prod3.readTree(prod3.writeValueAsString(po)),
                prod3.readTree(prod3.writeValueAsString(dto)),
                "生产语义 Jackson 3 下 JSON 必须逐字等价");
        String json3 = prod3.writeValueAsString(po);
        assertEquals(prod3.readTree(prod3.writeValueAsString(prod3.readValue(json3, po.getClass()))),
                prod3.readTree(prod3.writeValueAsString(prod3.readValue(json3, dto.getClass()))),
                "Jackson 3 反序列化往返后 JSON 必须逐字等价");
    }

    private static Map<String, Class<?>> instanceFields(Class<?> type) {
        Map<String, Class<?>> fields = new LinkedHashMap<>();
        for (Field f : type.getDeclaredFields()) {
            if (!Modifier.isStatic(f.getModifiers()) && !f.isSynthetic()) {
                fields.put(f.getName(), f.getType());
            }
        }
        return fields;
    }

    private static TreeSet<String> jacksonAnnotations(Class<?> type) {
        TreeSet<String> names = new TreeSet<>();
        for (Field f : type.getDeclaredFields()) {
            collectJackson(f.getAnnotations(), names);
        }
        for (Method m : type.getDeclaredMethods()) {
            collectJackson(m.getAnnotations(), names);
        }
        return names;
    }

    private static void collectJackson(Annotation[] annotations, TreeSet<String> names) {
        for (Annotation a : annotations) {
            String n = a.annotationType().getName();
            if (n.startsWith("com.fasterxml.jackson") || n.startsWith("tools.jackson")) {
                names.add(n);
            }
        }
    }

    /** 复刻 JacksonConfig.jackson3JavaTimeCustomizer 的生产语义（日期格式 + Number→String） */
    private static tools.jackson.databind.json.JsonMapper prodStyleJackson3() {
        tools.jackson.databind.module.SimpleModule module =
                new tools.jackson.databind.module.SimpleModule("ContractLock3");
        module.addSerializer(LocalDateTime.class,
                new tools.jackson.databind.ext.javatime.ser.LocalDateTimeSerializer(ControllerContractSupport.DATETIME_FORMAT));
        module.addDeserializer(LocalDateTime.class,
                new tools.jackson.databind.ext.javatime.deser.LocalDateTimeDeserializer(ControllerContractSupport.DATETIME_FORMAT));
        module.addSerializer(new tools.jackson.databind.ValueSerializer<Number>() {
            @Override
            public Class<?> handledType() {
                return Number.class;
            }

            @Override
            public void serialize(Number value, tools.jackson.core.JsonGenerator gen,
                                  tools.jackson.databind.SerializationContext ctxt) {
                if (value == null) {
                    gen.writeNull();
                    return;
                }
                gen.writeString(value.toString());
            }
        });
        return tools.jackson.databind.json.JsonMapper.builder().addModule(module).build();
    }
}
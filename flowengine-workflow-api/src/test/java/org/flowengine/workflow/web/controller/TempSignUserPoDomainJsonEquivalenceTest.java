package org.flowengine.workflow.web.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.flowengine.workflow.domain.model.user.TempSignUser;
import org.flowengine.workflow.infrastructure.workflow.persistence.TempSignUserPO;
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
 * TempSignUserPO ↔ TempSignUser JSON 契约等价锁定（wfapi1 门面读侧收敛）。
 *
 * <p>/temp-sign/list 与 /temp-sign/pending 原直接序列化 PO 列表给前端，
 * 门面返回类型改为域模型后必须保证 JSON 逐字不变。锁五件事（op1 同口径）：
 * ① 实例字段名→类型映射逐字相等（含顺序）；
 * ② Jackson 注解集相等（两侧均无注解）；
 * ③ 生产语义 Jackson 2 与默认 ObjectMapper 下全字段填充 JSON 树逐字相等；
 * ④ 同一 JSON 反序列化往返后仍逐字相等；
 * ⑤ 生产语义 Jackson 3（Boot 4 HTTP 实际映射器）下 JSON 树逐字相等。
 *
 * <p>infrastructure 仅以 test scope 进入本模块（主源码零引用，M3 只数主源码字节码边）。
 */
@Tag("dev")
@DisplayName("临时会签 PO 与域模型的 JSON 契约等价")
class TempSignUserPoDomainJsonEquivalenceTest {

    private static final LocalDateTime T1 = LocalDateTime.of(2026, 12, 12, 10, 0, 0);
    private static final LocalDateTime T2 = LocalDateTime.of(2026, 12, 13, 11, 0, 0);
    private static final LocalDateTime T3 = LocalDateTime.of(2026, 12, 14, 12, 0, 0);
    private static final LocalDateTime T4 = LocalDateTime.of(2026, 12, 15, 13, 0, 0);

    private static void populate(TempSignUserPO e) {
        e.setId(1L);
        e.setTempSignUserId("tsu-1");
        e.setInstId("inst-1");
        e.setProcKey("pk");
        e.setStepId("step-1");
        e.setStepName("步骤");
        e.setUserId("u1");
        e.setUserName("用户一");
        e.setTaskId("task-1");
        e.setParentTaskId("task-0");
        e.setAddUserId("u2");
        e.setAddUserName("用户二");
        e.setAddTime(T1);
        e.setDealStatus(0);
        e.setDealTime(T2);
        e.setDealOpinion("意见");
        e.setApprovalResult(1);
        e.setValidStatus(1);
        e.setAffectFlow(0);
        e.setRemark("备注");
        e.setDelFlag(0);
        e.setCreateTime(T3);
        e.setUpdateTime(T4);
    }

    private static void populate(TempSignUser e) {
        e.setId(1L);
        e.setTempSignUserId("tsu-1");
        e.setInstId("inst-1");
        e.setProcKey("pk");
        e.setStepId("step-1");
        e.setStepName("步骤");
        e.setUserId("u1");
        e.setUserName("用户一");
        e.setTaskId("task-1");
        e.setParentTaskId("task-0");
        e.setAddUserId("u2");
        e.setAddUserName("用户二");
        e.setAddTime(T1);
        e.setDealStatus(0);
        e.setDealTime(T2);
        e.setDealOpinion("意见");
        e.setApprovalResult(1);
        e.setValidStatus(1);
        e.setAffectFlow(0);
        e.setRemark("备注");
        e.setDelFlag(0);
        e.setCreateTime(T3);
        e.setUpdateTime(T4);
    }

    @Test
    @DisplayName("临时会签：PO 与域模型字段集/注解/双映射器 JSON 逐字等价")
    void 临时会签PO与域模型的JSON契约等价() throws Exception {
        TempSignUserPO po = new TempSignUserPO();
        TempSignUser domain = new TempSignUser();
        populate(po);
        populate(domain);
        assertJsonEquivalent(po, domain);
    }

    @Test
    @DisplayName("临时会签：全 null 空实例两侧 JSON 字段集一致（无额外默认值字段）")
    void 临时会签空实例JSON等价() throws Exception {
        assertJsonEquivalent(new TempSignUserPO(), new TempSignUser());
    }

    // ==================== 等价判定（ExternalConfigPoDtoJsonEquivalenceTest 同口径） ====================

    private static void assertJsonEquivalent(Object po, Object domain) throws Exception {
        assertEquals(instanceFields(po.getClass()), instanceFields(domain.getClass()),
                "实例字段集差分必须为 0");

        TreeSet<String> poJackson = jacksonAnnotations(po.getClass());
        TreeSet<String> domainJackson = jacksonAnnotations(domain.getClass());
        assertTrue(poJackson.isEmpty(), "PO 不应携带 Jackson 注解: " + poJackson);
        assertEquals(poJackson, domainJackson, "Jackson 注解语义必须等价");

        ObjectMapper plain = new ObjectMapper()
                .registerModule(new com.fasterxml.jackson.datatype.jsr310.JavaTimeModule());
        assertEquals(plain.readTree(plain.writeValueAsString(po.getClass().getDeclaredConstructor().newInstance())),
                plain.readTree(plain.writeValueAsString(domain.getClass().getDeclaredConstructor().newInstance())),
                "空实例 JSON 字段集必须一致");

        assertEquals(plain.readTree(plain.writeValueAsString(po)),
                plain.readTree(plain.writeValueAsString(domain)),
                "默认 ObjectMapper 下 JSON 必须逐字等价");
        ObjectMapper prod2 = prodStyleMapper();
        String prodJson = prod2.writeValueAsString(po);
        assertEquals(prod2.readTree(prodJson), prod2.readTree(prod2.writeValueAsString(domain)),
                "生产语义 Jackson 2 下 JSON 必须逐字等价");

        Object poBack = prod2.readValue(prodJson, po.getClass());
        Object domainBack = prod2.readValue(prodJson, domain.getClass());
        assertEquals(prod2.readTree(prod2.writeValueAsString(poBack)),
                prod2.readTree(prod2.writeValueAsString(domainBack)),
                "反序列化往返后 JSON 必须逐字等价");

        tools.jackson.databind.json.JsonMapper prod3 = prodStyleJackson3();
        assertEquals(prod3.readTree(prod3.writeValueAsString(po)),
                prod3.readTree(prod3.writeValueAsString(domain)),
                "生产语义 Jackson 3 下 JSON 必须逐字等价");
        String json3 = prod3.writeValueAsString(po);
        assertEquals(prod3.readTree(prod3.writeValueAsString(prod3.readValue(json3, po.getClass()))),
                prod3.readTree(prod3.writeValueAsString(prod3.readValue(json3, domain.getClass()))),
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
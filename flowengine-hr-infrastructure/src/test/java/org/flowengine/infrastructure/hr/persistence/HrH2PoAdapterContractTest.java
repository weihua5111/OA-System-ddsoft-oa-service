package org.flowengine.infrastructure.hr.persistence;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.fasterxml.jackson.annotation.JsonIgnore;
import com.fasterxml.jackson.annotation.JsonProperty;
import org.flowengine.hr.domain.common.JsonBlockDeserializer;
import org.flowengine.hr.domain.common.JsonBlockSerializer;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import tools.jackson.databind.annotation.JsonDeserialize;
import tools.jackson.databind.annotation.JsonSerialize;
import tools.jackson.databind.ser.std.ToStringSerializer;

import java.lang.annotation.Annotation;
import java.lang.reflect.AnnotatedElement;
import java.lang.reflect.Field;
import java.lang.reflect.Modifier;
import java.lang.reflect.ParameterizedType;
import java.lang.reflect.Type;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * M4 hr H2 批适配器契约锁定：PO 表映射与剥离前域实体注解逐字一致、
 * Mapper 泛型已挂 PO、域实体无 MP 注解残留、Jackson 契约键与审计列屏蔽逐字不变
 * （照 HrH1PoAdapterContractTest 口径，别名/JSON 整块列改为逐实体数据驱动）。
 *
 * <p>列集期望值硬编码自剥离前域实体（仅 @TableName + @TableId(ASSIGN_ID)，
 * 无 @TableField/fill/@TableLogic/@Version，列名由 camelCase→snake_case 推导），
 * 任何一侧改列名/加注解/改主键策略都会红。
 */
@DisplayName("hr H2 十实体 PO 适配器契约与域纯净锁定")
@Tag("dev")
class HrH2PoAdapterContractTest {

    private static final String PO_PKG = "org.flowengine.infrastructure.hr.persistence.";
    private static final String MAPPER_PKG = "org.flowengine.infrastructure.hr.mapper.";
    private static final String DOM_ROOT = "org.flowengine.hr.domain.";

    /**
     * 单实体契约：表名、列集（剥离前逐字）、域包、额外 @JsonIgnore 列、createTime 是否屏蔽、
     * @JsonProperty 契约键别名（字段名→键）、JSON 整块 text 列（JsonBlock 序列化器对）。
     */
    private record Case(String name, String domPkg, String table, List<String> columns,
                        List<String> extraIgnored, boolean createTimeIgnored,
                        Map<String, String> aliases, List<String> jsonBlockFields) {
    }

    private static final List<Case> CASES = List.of(
            new Case("HrReminder", "core", "hr_reminder",
                    cols("id", "kind", "userId", "userName", "dueDate", "content", "handled", "remark",
                            "delFlag", "tenantId", "revision", "createBy", "createTime", "updateBy", "updateTime"),
                    List.of(), true, Map.of("content", "text"), List.of()),
            new Case("HrCertificate", "core", "hr_certificate",
                    cols("id", "userId", "type", "certNo", "issuer", "issueDate", "expireDate", "attachments",
                            "remark", "delFlag", "tenantId", "revision", "createBy", "createTime", "updateBy", "updateTime"),
                    List.of(), true, Map.of(), List.of("attachments")),
            new Case("HrChangeLog", "core", "hr_change_log",
                    cols("id", "entity", "entityId", "entityName", "field", "beforeValue", "afterValue",
                            "sourceDoc", "operator", "ip", "remark", "delFlag", "tenantId", "revision",
                            "createBy", "createTime", "updateBy", "updateTime"),
                    List.of("revision"), false,
                    Map.of("beforeValue", "before", "afterValue", "after", "createTime", "time"), List.of()),
            new Case("HrHeadcount", "core", "hr_headcount",
                    cols("id", "deptId", "postId", "year", "count", "reason", "remark",
                            "delFlag", "tenantId", "revision", "createBy", "createTime", "updateBy", "updateTime"),
                    List.of(), true, Map.of(), List.of()),
            new Case("HrTalent", "core", "hr_talent",
                    cols("id", "name", "source", "userId", "tags", "performance", "potential", "remark",
                            "delFlag", "tenantId", "revision", "createBy", "createTime", "updateBy", "updateTime"),
                    List.of(), true, Map.of(), List.of("tags")),
            new Case("HrRegularization", "core", "hr_regularization",
                    cols("id", "userId", "regularDate", "newLevelId", "newSalary", "summary", "evaluation",
                            "approvalStatus", "processInstanceId", "approvedBy", "approvedTime", "approvalComment",
                            "remark", "delFlag", "tenantId", "revision", "createBy", "createTime", "updateBy", "updateTime"),
                    List.of(), true, Map.of("approvalStatus", "status"), List.of()),
            new Case("HrOffboarding", "core", "hr_offboarding",
                    cols("id", "userId", "type", "lastWorkDate", "reason", "handover", "settlementDays",
                            "attachments", "approvalStatus", "processInstanceId", "approvedBy", "approvedTime",
                            "approvalComment", "remark", "delFlag", "tenantId", "revision",
                            "createBy", "createTime", "updateBy", "updateTime"),
                    List.of(), true, Map.of("approvalStatus", "status"), List.of("handover", "attachments")),
            new Case("HrCourse", "talent", "hr_course",
                    cols("id", "name", "category", "lecturer", "hours", "credits", "description", "attachments",
                            "remark", "delFlag", "tenantId", "revision", "createBy", "createTime", "updateBy", "updateTime"),
                    List.of(), true, Map.of(), List.of("attachments")),
            new Case("HrTrainingPlan", "talent", "hr_training_plan",
                    cols("id", "name", "year", "courseIds", "budget", "scopeDeptIds", "status",
                            "processInstanceId", "remark", "delFlag", "tenantId", "revision",
                            "createBy", "createTime", "updateBy", "updateTime"),
                    List.of(), true, Map.of(), List.of("courseIds", "scopeDeptIds")),
            new Case("HrSocialEnrollment", "payroll", "hr_social_enrollment",
                    cols("id", "userId", "schemeId", "base", "startMonth", "endMonth", "remark",
                            "delFlag", "tenantId", "revision", "createBy", "createTime", "updateBy", "updateTime"),
                    List.of(), true, Map.of(), List.of()));

    /** 字段名清单转期望列名（camelCase→snake_case，与剥离前 MP 默认推导一致）。 */
    private static List<String> cols(String... fieldNames) {
        List<String> out = new ArrayList<>();
        for (String n : fieldNames) {
            out.add(n.replaceAll("([A-Z])", "_$1").toLowerCase());
        }
        return out;
    }

    static Stream<Arguments> cases() {
        return CASES.stream().map(c -> Arguments.of(c.name()));
    }

    private static Case caseOf(String name) {
        return CASES.stream().filter(c -> c.name().equals(name)).findFirst().orElseThrow();
    }

    private static Class<?> po(String name) throws ClassNotFoundException {
        return Class.forName(PO_PKG + name + "PO");
    }

    private static Class<?> dom(Case c) throws ClassNotFoundException {
        return Class.forName(DOM_ROOT + c.domPkg() + ".entity." + c.name());
    }

    private static List<Field> instanceFields(Class<?> type) {
        List<Field> out = new ArrayList<>();
        for (Field f : type.getDeclaredFields()) {
            if (!Modifier.isStatic(f.getModifiers()) && !f.isSynthetic()) {
                out.add(f);
            }
        }
        return out;
    }

    private static List<String> mpAnnotations(AnnotatedElement element) {
        List<String> out = new ArrayList<>();
        for (Annotation a : element.getAnnotations()) {
            if (a.annotationType().getName().startsWith("com.baomidou")) {
                out.add(a.annotationType().getSimpleName());
            }
        }
        return out;
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("cases")
    void po表名与主键策略逐字锁定(String name) throws Exception {
        Case c = caseOf(name);
        Class<?> poClass = po(name);
        TableName tableName = poClass.getAnnotation(TableName.class);
        assertNotNull(tableName, name + "PO 必须带 @TableName");
        assertEquals(c.table(), tableName.value());
        Field id = poClass.getDeclaredField("id");
        TableId tableId = id.getAnnotation(TableId.class);
        assertNotNull(tableId, name + "PO.id 必须带 @TableId");
        assertEquals(IdType.ASSIGN_ID, tableId.type());
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("cases")
    void po列集与剥离前逐字一致_无额外mp注解(String name) throws Exception {
        Case c = caseOf(name);
        Class<?> poClass = po(name);
        List<String> actualColumns = instanceFields(poClass).stream()
                .map(f -> f.getName().replaceAll("([A-Z])", "_$1").toLowerCase())
                .toList();
        assertEquals(c.columns(), actualColumns, name + "PO 列集与剥离前域实体不一致");
        // 类级只允许 @TableName；字段级只允许 id 上的 @TableId（无 fill/@TableLogic/@Version/@TableField）
        assertEquals(List.of("TableName"), mpAnnotations(poClass));
        for (Field f : instanceFields(poClass)) {
            assertEquals(f.getName().equals("id") ? List.of("TableId") : List.of(),
                    mpAnnotations(f), name + "PO." + f.getName() + " 出现额外 MP 注解");
        }
        // PO 与域实体字段集（名+类型）完全一致
        Class<?> domClass = dom(c);
        assertEquals(
                instanceFields(domClass).stream().map(f -> f.getName() + ":" + f.getType().getSimpleName()).toList(),
                instanceFields(poClass).stream().map(f -> f.getName() + ":" + f.getType().getSimpleName()).toList(),
                name + " PO 与域实体字段集差分必须为 0");
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("cases")
    void mapper泛型已挂po(String name) throws Exception {
        Class<?> mapper = Class.forName(MAPPER_PKG + name + "Mapper");
        Class<?> poClass = po(name);
        boolean bound = false;
        for (Type t : mapper.getGenericInterfaces()) {
            if (t instanceof ParameterizedType pt
                    && "com.baomidou.mybatisplus.core.mapper.BaseMapper".equals(((Class<?>) pt.getRawType()).getName())) {
                bound = pt.getActualTypeArguments()[0] == poClass;
            }
        }
        assertTrue(bound, name + "Mapper 泛型必须挂 " + name + "PO");
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("cases")
    void 域实体无mp注解残留(String name) throws Exception {
        Class<?> domClass = dom(caseOf(name));
        assertTrue(mpAnnotations(domClass).isEmpty(), name + " 类级残留 MP 注解");
        for (Field f : instanceFields(domClass)) {
            assertTrue(mpAnnotations(f).isEmpty(), name + "." + f.getName() + " 残留 MP 注解");
        }
        Arrays.stream(domClass.getMethods())
                .filter(m -> m.getDeclaringClass() == domClass)
                .forEach(m -> assertTrue(mpAnnotations(m).isEmpty(), name + "#" + m.getName() + " 残留 MP 注解"));
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("cases")
    void jackson契约键与审计列屏蔽逐字锁定(String name) throws Exception {
        Case c = caseOf(name);
        Class<?> domClass = dom(c);

        // Long 字段（雪花 id 与外键）全部字符串出参，防前端精度丢失
        for (Field f : instanceFields(domClass)) {
            if (f.getType() == Long.class) {
                JsonSerialize ser = f.getAnnotation(JsonSerialize.class);
                assertNotNull(ser, name + "." + f.getName() + " Long 字段必须保留 @JsonSerialize");
                assertEquals(ToStringSerializer.class, ser.using(), name + "." + f.getName());
            }
        }

        // 审计列屏蔽：delFlag/tenantId/createBy/updateBy/updateTime 恒屏蔽；createTime 按实体口径
        List<String> ignored = new ArrayList<>(List.of("delFlag", "tenantId", "createBy", "updateBy", "updateTime"));
        ignored.addAll(c.extraIgnored());
        if (c.createTimeIgnored()) {
            ignored.add("createTime");
        }
        for (Field f : instanceFields(domClass)) {
            boolean shouldIgnore = ignored.contains(f.getName());
            assertEquals(shouldIgnore, f.getAnnotation(JsonIgnore.class) != null,
                    name + "." + f.getName() + " @JsonIgnore 口径变化");
        }

        // B4-T4 契约键别名逐字（core.ts 消费），其余字段不得出现 @JsonProperty 改名
        for (Field f : instanceFields(domClass)) {
            JsonProperty alias = f.getAnnotation(JsonProperty.class);
            assertEquals(c.aliases().get(f.getName()), alias == null ? null : alias.value(),
                    name + "." + f.getName() + " @JsonProperty 契约键变化");
        }

        // JSON 整块 text 列：JsonBlock 序列化/反序列化器成对保留
        for (Field f : instanceFields(domClass)) {
            if (c.jsonBlockFields().contains(f.getName())) {
                assertEquals(JsonBlockSerializer.class, f.getAnnotation(JsonSerialize.class).using(),
                        name + "." + f.getName() + " JsonBlock 序列化器变化");
                assertEquals(JsonBlockDeserializer.class, f.getAnnotation(JsonDeserialize.class).using(),
                        name + "." + f.getName() + " JsonBlock 反序列化器变化");
            } else if (f.getType() == String.class && !c.aliases().containsKey(f.getName())) {
                JsonSerialize ser = f.getAnnotation(JsonSerialize.class);
                assertTrue(ser == null || ser.using() != JsonBlockSerializer.class,
                        name + "." + f.getName() + " 不得新增 JsonBlock 序列化");
            }
        }
    }
}

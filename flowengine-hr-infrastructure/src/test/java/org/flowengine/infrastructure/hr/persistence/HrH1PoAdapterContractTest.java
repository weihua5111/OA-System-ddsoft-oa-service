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
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * M4 hr H1 批适配器契约锁定：PO 表映射与剥离前域实体注解逐字一致、
 * Mapper 泛型已挂 PO、域实体无 MP 注解残留、Jackson 契约键与审计列屏蔽逐字不变。
 *
 * <p>列集期望值硬编码自剥离前域实体（仅 @TableName + @TableId(ASSIGN_ID)，
 * 无 @TableField/fill/@TableLogic/@Version，列名由 camelCase→snake_case 推导），
 * 任何一侧改列名/加注解/改主键策略都会红。
 */
@DisplayName("hr H1 十实体 PO 适配器契约与域纯净锁定")
@Tag("dev")
class HrH1PoAdapterContractTest {

    private static final String PO_PKG = "org.flowengine.infrastructure.hr.persistence.";
    private static final String MAPPER_PKG = "org.flowengine.infrastructure.hr.mapper.";
    private static final String DOM_ROOT = "org.flowengine.hr.domain.";

    /** 单实体契约：表名、列集（剥离前逐字）、域包、额外 @JsonIgnore 列、createTime 是否屏蔽。 */
    private record Case(String name, String domPkg, String table, List<String> columns,
                        List<String> extraIgnored, boolean createTimeIgnored) {
    }

    private static final List<Case> CASES = List.of(
            new Case("HrReminderRule", "core", "hr_reminder_rule",
                    cols("id", "kind", "aheadDays", "enabled", "remark", "delFlag", "tenantId", "revision", "createBy", "createTime", "updateBy", "updateTime"),
                    List.of(), true),
            new Case("HrHandoverItem", "core", "hr_handover_item",
                    cols("id", "offboardingId", "item", "owner", "done", "remark", "delFlag", "tenantId", "revision", "createBy", "createTime", "updateBy", "updateTime"),
                    List.of(), true),
            new Case("HrHeadcountLog", "core", "hr_headcount_log",
                    cols("id", "headcountId", "deptId", "postId", "year", "beforeCount", "afterCount", "reason", "operator", "remark", "delFlag", "tenantId", "revision", "createBy", "createTime", "updateBy", "updateTime"),
                    List.of("revision"), false),
            new Case("HrFamily", "core", "hr_family",
                    cols("id", "userId", "name", "relation", "phone", "workUnit", "remark", "delFlag", "tenantId", "revision", "createBy", "createTime", "updateBy", "updateTime"),
                    List.of(), true),
            new Case("HrEducation", "core", "hr_education",
                    cols("id", "userId", "school", "major", "degree", "startDate", "endDate", "remark", "delFlag", "tenantId", "revision", "createBy", "createTime", "updateBy", "updateTime"),
                    List.of(), true),
            new Case("HrWorkExp", "core", "hr_work_exp",
                    cols("id", "userId", "company", "position", "startDate", "endDate", "description", "remark", "delFlag", "tenantId", "revision", "createBy", "createTime", "updateBy", "updateTime"),
                    List.of(), true),
            new Case("HrPerfIndicator", "talent", "hr_perf_indicator",
                    cols("id", "name", "definition", "dataSource", "weightMin", "weightMax", "sequence", "remark", "delFlag", "tenantId", "revision", "createBy", "createTime", "updateBy", "updateTime"),
                    List.of(), true),
            new Case("HrBlacklist", "core", "hr_blacklist",
                    cols("id", "name", "phone", "reason", "attachments", "remark", "delFlag", "tenantId", "revision", "createBy", "createTime", "updateBy", "updateTime"),
                    List.of(), true),
            new Case("HrTalentFollow", "core", "hr_talent_follow",
                    cols("id", "talentId", "followTime", "content", "followBy", "remark", "delFlag", "tenantId", "revision", "createBy", "createTime", "updateBy", "updateTime"),
                    List.of(), true),
            new Case("HrTaxDeduction", "payroll", "hr_tax_deduction",
                    cols("id", "userId", "kind", "monthlyAmount", "year", "reviewed", "remark", "delFlag", "tenantId", "revision", "createBy", "createTime", "updateBy", "updateTime"),
                    List.of(), true));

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

        // id 雪花 Long 字符串出参
        JsonSerialize idSer = domClass.getDeclaredField("id").getAnnotation(JsonSerialize.class);
        assertNotNull(idSer, name + ".id 必须保留 @JsonSerialize");
        assertEquals(ToStringSerializer.class, idSer.using());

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

        if (name.equals("HrTalentFollow")) {
            // B4-T4 契约键 time/text/by 逐字（core.ts HrTalent.follows[]）
            assertEquals("time", domClass.getDeclaredField("followTime").getAnnotation(JsonProperty.class).value());
            assertEquals("text", domClass.getDeclaredField("content").getAnnotation(JsonProperty.class).value());
            assertEquals("by", domClass.getDeclaredField("followBy").getAnnotation(JsonProperty.class).value());
        }
        if (name.equals("HrBlacklist")) {
            Field attachments = domClass.getDeclaredField("attachments");
            assertEquals(JsonBlockSerializer.class, attachments.getAnnotation(JsonSerialize.class).using());
            assertEquals(JsonBlockDeserializer.class, attachments.getAnnotation(JsonDeserialize.class).using());
        }
        // 其余业务字段不得出现 @JsonProperty 改名（出参键=字段名）
        for (Field f : instanceFields(domClass)) {
            if (name.equals("HrTalentFollow") && List.of("followTime", "content", "followBy").contains(f.getName())) {
                continue;
            }
            assertNull(f.getAnnotation(JsonProperty.class), name + "." + f.getName() + " 不得新增契约键别名");
        }
    }
}
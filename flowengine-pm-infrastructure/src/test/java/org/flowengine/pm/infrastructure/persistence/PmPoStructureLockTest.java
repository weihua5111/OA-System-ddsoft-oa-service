package org.flowengine.pm.infrastructure.persistence;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.fasterxml.jackson.databind.annotation.JsonSerialize;
import com.fasterxml.jackson.databind.ser.std.ToStringSerializer;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

import java.lang.annotation.Annotation;
import java.lang.reflect.Field;
import java.util.Map;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * M4 pm P1/P2 结构锁定：PO 的表映射与纯化前实体逐字一致，域实体不再携带任何 MyBatis-Plus 注解，
 * Jackson 契约键（id 字符串序列化）留在域实体侧不动。
 *
 * <p>本批各表原实体只有 @TableName + @TableId(ASSIGN_ID) 两处 MP 注解，
 * 无 @TableField(fill)/typeHandler/autoResultMap——PO 侧也不允许凭空多出任何映射注解。
 */
@DisplayName("PM P1 PO 表映射结构锁定")
@Tag("dev")
@Tag("local")
class PmPoStructureLockTest {

    private static final Map<String, String> TABLES = Map.ofEntries(
            Map.entry("PmTag", "pm_tag"),
            Map.entry("PmViewConfig", "pm_view_config"),
            Map.entry("PmProgram", "pm_program"),
            Map.entry("PmTaskUser", "pm_task_user"),
            Map.entry("PmCapacity", "pm_capacity"),
            Map.entry("PmDocDir", "pm_doc_dir"),
            Map.entry("PmDocVersion", "pm_doc_version"),
            Map.entry("PmLeave", "pm_leave"),
            Map.entry("PmProjectType", "pm_project_type"),
            Map.entry("PmRate", "pm_rate"),
            Map.entry("PmStage", "pm_stage"),
            Map.entry("PmStakeholder", "pm_stakeholder"),
            Map.entry("PmTaskDep", "pm_task_dep"),
            // M4 pm P2a 批（Comment/Attachment/Rule/Calendar/DailySnapshot）
            Map.entry("PmComment", "pm_comment"),
            Map.entry("PmAttachment", "pm_attachment"),
            Map.entry("PmRule", "pm_rule"),
            Map.entry("PmCalendar", "pm_calendar"),
            Map.entry("PmDailySnapshot", "pm_daily_snapshot"),
            // M4 pm P2b 批（Activity/Baseline/BaselineItem/BudgetItem/Document/Iteration/Notification/Recycle）
            Map.entry("PmActivity", "pm_activity"),
            Map.entry("PmBaseline", "pm_baseline"),
            Map.entry("PmBaselineItem", "pm_baseline_item"),
            Map.entry("PmBudgetItem", "pm_budget_item"),
            Map.entry("PmDocument", "pm_document"),
            Map.entry("PmIteration", "pm_iteration"),
            Map.entry("PmNotification", "pm_notification"),
            Map.entry("PmRecycle", "pm_recycle"),
            // M4 pm P3 批（Change/CostRecord/Issue/Milestone/Risk/Worklog）
            Map.entry("PmChange", "pm_change"),
            Map.entry("PmCostRecord", "pm_cost_record"),
            Map.entry("PmIssue", "pm_issue"),
            Map.entry("PmMilestone", "pm_milestone"),
            Map.entry("PmRisk", "pm_risk"),
            Map.entry("PmWorklog", "pm_worklog"));

    static Stream<String> names() {
        return TABLES.keySet().stream().sorted();
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("names")
    void PO表名与主键策略逐字一致(String name) throws Exception {
        Class<?> po = Class.forName("org.flowengine.infrastructure.pm.persistence." + name + "PO");
        TableName tableName = po.getAnnotation(TableName.class);
        assertThat(tableName).isNotNull();
        assertThat(tableName.value()).isEqualTo(TABLES.get(name));
        assertThat(tableName.autoResultMap()).isFalse();

        Field id = po.getDeclaredField("id");
        TableId tableId = id.getAnnotation(TableId.class);
        assertThat(tableId).isNotNull();
        assertThat(tableId.type()).isEqualTo(IdType.ASSIGN_ID);

        for (Field f : po.getDeclaredFields()) {
            assertThat(f.getAnnotation(TableField.class))
                    .as("本批原实体无 @TableField，PO 不得凭空多出列映射注解: " + f.getName()).isNull();
        }
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("names")
    void 域实体零MP注解且Jackson契约键保留(String name) throws Exception {
        Class<?> dom = Class.forName("org.flowengine.pm.domain.model.entity." + name);
        assertNoMp(dom.getAnnotations());
        for (Field f : dom.getDeclaredFields()) {
            assertNoMp(f.getAnnotations());
        }
        Field id = dom.getDeclaredField("id");
        JsonSerialize jsonSerialize = id.getAnnotation(JsonSerialize.class);
        assertThat(jsonSerialize).as("id 字符串序列化（前端精度契约）必须留在域实体").isNotNull();
        assertThat(jsonSerialize.using()).isEqualTo(ToStringSerializer.class);
    }

    private static void assertNoMp(Annotation[] annotations) {
        for (Annotation a : annotations) {
            assertThat(a.annotationType().getName()).doesNotStartWith("com.baomidou");
        }
    }
}
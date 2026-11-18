package org.flowengine.hr.application.talent.cmd;

import lombok.Data;
import org.flowengine.hr.domain.common.JsonBlockDeserializer;
import org.flowengine.hr.domain.common.JsonBlockSerializer;
import tools.jackson.databind.annotation.JsonDeserialize;
import tools.jackson.databind.annotation.JsonSerialize;

import java.io.Serial;
import java.io.Serializable;
import java.math.BigDecimal;

/**
 * 培训计划新增/修改入参（前端 HrTrainingPlan，types/api/hr/talent.ts L107-116）。
 * 20261117-chenweihua：year 四位整数年份；courseIds 必选非空且课程须存在；budget 非负；
 * scopeDeptIds 必选非空（training/plan.vue planFieldsError 口径，保存与启用共用）；
 * courseIds/scopeDeptIds JSON 整块透传；status/processInstanceId 服务端维护（创建置 draft，
 * 启用/关闭动作归 T5）；revision 可缺省（B4-T4：冻结 DTO 无 revision，服务回退先读值，乐观锁语义不变）。
 */
@Data
public class HrTrainingPlanCmd implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /** 主键（修改必带） */
    private Long id;

    /** 计划名称（创建必填） */
    private String name;

    /** 计划年度（四位整数年份 1000~9999） */
    private Integer year;

    /** 课程 hr_course.id 数组 JSON 文本（契约 courseIds，必选非空），整块透传 */
    @JsonSerialize(using = JsonBlockSerializer.class)
    @JsonDeserialize(using = JsonBlockDeserializer.class)
    private String courseIds;

    /** 培训预算（元，非负有效数字） */
    private BigDecimal budget;

    /** 适用部门 sys_dept.dept_id 数组 JSON 文本（契约 scopeDeptIds，必选非空），整块透传 */
    @JsonSerialize(using = JsonBlockSerializer.class)
    @JsonDeserialize(using = JsonBlockDeserializer.class)
    private String scopeDeptIds;

    /** 备注 */
    private String remark;

    /** 乐观锁版本号：可缺省（回退先读值），显式携带则校验 */
    private Integer revision;
}

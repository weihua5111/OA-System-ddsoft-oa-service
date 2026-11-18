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
 * 培训课程新增/修改入参（前端 HrCourse，types/api/hr/talent.ts L97-106）。
 * 20261117-chenweihua：category 白名单 通用/专业/管理（种子中文枚举）；名称全库唯一（排除自身）；
 * hours&gt;0、credits≥0（course.vue courseFieldsError 口径）；attachments JSON 整块透传（缺省 []）；
 * revision 可缺省（B4-T4：冻结 DTO 无 revision，服务回退先读值，乐观锁语义不变）。
 */
@Data
public class HrCourseCmd implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /** 主键（修改必带） */
    private Long id;

    /** 课程名称（创建必填，全库唯一） */
    private String name;

    /** 课程类别：通用 / 专业 / 管理 */
    private String category;

    /** 讲师 */
    private String lecturer;

    /** 课时（小时，>0 有效数字；种子整数但 DTO number 允许小数） */
    private BigDecimal hours;

    /** 学分（非负有效数字；完成态报名按课程学分沉淀） */
    private BigDecimal credits;

    /** 课程大纲与目标说明（长文本） */
    private String description;

    /** 课件附件 JSON 文本 [{name, url}]（契约 attachments HrAttachment[]），整块透传（缺省 []） */
    @JsonSerialize(using = JsonBlockSerializer.class)
    @JsonDeserialize(using = JsonBlockDeserializer.class)
    private String attachments;

    /** 备注 */
    private String remark;

    /** 乐观锁版本号：可缺省（回退先读值），显式携带则校验 */
    private Integer revision;
}

package org.flowengine.hr.application.core.cmd;

import lombok.Data;
import org.flowengine.hr.domain.common.JsonBlockDeserializer;
import org.flowengine.hr.domain.common.JsonBlockSerializer;
import tools.jackson.databind.annotation.JsonDeserialize;

import java.io.Serial;
import java.io.Serializable;
import java.math.BigDecimal;
import tools.jackson.databind.annotation.JsonSerialize;

/**
 * 入职单新增/修改入参（前端 HrOnboarding，core.ts）。
 * 20261117-chenweihua：checklist/attachments 是 JSON 整块 text String 透传；
 * 单据审批字段由服务端维护（创建置 draft）；candidateId 创建后不可迁移；revision 可缺省（B4-T4：冻结 DTO 无 revision，服务回退先读值，乐观锁语义不变）。
 */
@Data
public class HrOnboardingCmd implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /** 主键（修改必带） */
    private Long id;

    /** 候选人 id（招聘域，可空：直接录入；创建后不可修改） */
    private Long candidateId;

    /** 候选人姓名（必填） */
    private String name;

    /** 联系电话 */
    private String phone;

    /** 拟入职部门 sys_dept.dept_id */
    private Long deptId;

    /** 拟入职岗位 sys_post.post_id */
    private Long postId;

    /** 拟定职级 hr_job_level.id */
    private Long levelId;

    /** 拟入职日期 yyyy-MM-dd */
    private String plannedEntryDate;

    /** 工号（生效时回填，唯一性由服务端收敛） */
    private String employeeNo;

    /** 试用期月数 */
    private Integer probationMonths;

    /** 定薪（元/月） */
    private BigDecimal salary;

    /** 入职清单 JSON 文本 [{item, done, owner}]，整块透传 */
    @JsonSerialize(using = JsonBlockSerializer.class)
    @JsonDeserialize(using = JsonBlockDeserializer.class)
    private String checklist;

    /** 附件 JSON 文本 [{name, url}]，整块透传 */
    @JsonSerialize(using = JsonBlockSerializer.class)
    @JsonDeserialize(using = JsonBlockDeserializer.class)
    private String attachments;

    /** 备注 */
    private String remark;

    /** 乐观锁版本号：可缺省（回退先读值），显式携带则校验 */
    private Integer revision;
}
package org.flowengine.hr.application.talent.vo;

import lombok.Data;
import org.flowengine.hr.domain.talent.entity.HrJobPosting;
import tools.jackson.databind.annotation.JsonSerialize;
import tools.jackson.databind.ser.std.ToStringSerializer;

import java.io.Serial;
import java.io.Serializable;
import java.math.BigDecimal;

/**
 * 职位释放出参（契约 HrJobPosting，types/api/hr/talent.ts L18-29）。
 * 20261117-chenweihua：B3-T5 薪资字段级掩码（R49，需求说明 salaryMin/salaryMax 口径）——
 * 无 SALARY_VIEW 持码者 salaryMin/salaryMax 置 null（posting.vue 展示「授权可见」），持码明文；
 * 只读投影拷贝掩码，禁改原实体（防污染回写）。其余字段契约均 NOT NULL DEFAULT ''，原样透传。
 */
@Data
public class HrJobPostingVo implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /** 主键（字符串出参防前端精度丢失） */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long id;

    /** 来源招聘需求 id */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long demandId;

    /** 职位名称 */
    private String title;

    /** 岗位职责 JD */
    private String jd;

    /** 任职要求 */
    private String requirements;

    /** 薪资区间下限（元/月；无 SALARY_VIEW → null 掩码） */
    private BigDecimal salaryMin;

    /** 薪资区间上限（元/月；无 SALARY_VIEW → null 掩码） */
    private BigDecimal salaryMax;

    /** 工作地 */
    private String location;

    /** 招聘渠道 */
    private String channel;

    /** 状态机：open/paused/closed */
    private String status;

    /** 乐观锁版本号（出参保留，照 B1） */
    private Integer revision;

    /** 备注 */
    private String remark;

    /** 实体 → VO（只读投影，无副作用；canSalary=false 时薪资区间置 null，不改原实体） */
    public static HrJobPostingVo from(HrJobPosting entity, boolean canSalary) {
        HrJobPostingVo vo = new HrJobPostingVo();
        vo.setId(entity.getId());
        vo.setDemandId(entity.getDemandId());
        vo.setTitle(entity.getTitle());
        vo.setJd(entity.getJd());
        vo.setRequirements(entity.getRequirements());
        vo.setSalaryMin(canSalary ? entity.getSalaryMin() : null);
        vo.setSalaryMax(canSalary ? entity.getSalaryMax() : null);
        vo.setLocation(entity.getLocation());
        vo.setChannel(entity.getChannel());
        vo.setStatus(entity.getStatus());
        vo.setRevision(entity.getRevision());
        vo.setRemark(entity.getRemark());
        return vo;
    }
}
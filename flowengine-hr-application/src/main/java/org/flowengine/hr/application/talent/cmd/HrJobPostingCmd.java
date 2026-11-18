package org.flowengine.hr.application.talent.cmd;

import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.math.BigDecimal;

/**
 * 职位发布新增/修改入参（前端 HrJobPosting，types/api/hr/talent.ts L18-29）。
 * 20261117-chenweihua：salaryMin/salaryMax 元/月非负且下限≤上限（posting.vue salaryError 口径）；
 * 写入侧留痕薪资掩码与展示门控（hr:payroll:salary:view）归 T5/T4，本 Cmd 明文承接；
 * status 服务端维护（创建置 open，pause/close 动作归 T5），不接受入参；revision 可缺省（B4-T4：冻结 DTO 无 revision，服务回退先读值，乐观锁语义不变）。
 */
@Data
public class HrJobPostingCmd implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /** 主键（修改必带） */
    private Long id;

    /** 来源招聘需求 hr_recruit_demand.id（创建必填，须存在） */
    private Long demandId;

    /** 职位名称（创建必填） */
    private String title;

    /** 岗位职责 JD（长文本） */
    private String jd;

    /** 任职要求（长文本） */
    private String requirements;

    /** 薪资区间下限（元/月，非负有效数字） */
    private BigDecimal salaryMin;

    /** 薪资区间上限（元/月，非负且≥下限） */
    private BigDecimal salaryMax;

    /** 工作地 */
    private String location;

    /** 招聘渠道（种子中文枚举）：内推 / 猎头 / 招聘网站 / 校园招聘 */
    private String channel;

    /** 备注 */
    private String remark;

    /** 乐观锁版本号：可缺省（回退先读值），显式携带则校验 */
    private Integer revision;
}

package org.flowengine.hr.application.talent.cmd;

import lombok.Data;

import java.io.Serial;
import java.io.Serializable;

/**
 * 招聘需求新增/修改入参（前端 HrRecruitDemand，types/api/hr/talent.ts L5-17）。
 * 20261117-chenweihua：deadline 'yyyy-MM-dd' 字符串透传（服务层正则+历法双门，照 B2 requireEffectDate）；
 * status/processInstanceId 审批字段服务端维护（创建置 draft，流转归 T5），createBy/createTime 落公共列
 * 由审计承接，均不接受入参；revision 可缺省（B4-T4：冻结 DTO 无 revision，服务回退先读值，乐观锁语义不变）。
 */
@Data
public class HrRecruitDemandCmd implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /** 主键（修改必带） */
    private Long id;

    /** 用人部门 sys_dept.dept_id（创建必填） */
    private Long deptId;

    /** 招聘岗位 sys_post.post_id（创建必填） */
    private Long postId;

    /** 需求人数（正整数，demand.vue demandFieldsError 口径） */
    private Integer headcount;

    /** 期望到岗截止日 yyyy-MM-dd（创建必填，有效日历日） */
    private String deadline;

    /** 招聘原因 */
    private String reason;

    /** 超编特批说明（超编判定消费 hr_headcount 归 T5；未超编空串原样存取） */
    private String overReason;

    /** 备注 */
    private String remark;

    /** 乐观锁版本号：可缺省（回退先读值），显式携带则校验 */
    private Integer revision;
}

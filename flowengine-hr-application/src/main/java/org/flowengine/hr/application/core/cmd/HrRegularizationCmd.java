package org.flowengine.hr.application.core.cmd;

import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.math.BigDecimal;

/**
 * 转正单新增/修改入参（前端 HrRegularization，core.ts）。
 * 20261117-chenweihua：单据审批字段由服务端维护（创建置 draft）；
 * userId 创建后不可迁移；revision 可缺省（B4-T4：冻结 DTO 无 revision，服务回退先读值，乐观锁语义不变）。
 */
@Data
public class HrRegularizationCmd implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /** 主键（修改必带） */
    private Long id;

    /** 员工 sys_user.user_id（创建必填，不可修改） */
    private Long userId;

    /** 转正日期 yyyy-MM-dd */
    private String regularDate;

    /** 转正后职级 hr_job_level.id */
    private Long newLevelId;

    /** 转正后薪资（元/月） */
    private BigDecimal newSalary;

    /** 试用期个人总结 */
    private String summary;

    /** 上级评价 */
    private String evaluation;

    /** 备注 */
    private String remark;

    /** 乐观锁版本号：可缺省（回退先读值），显式携带则校验 */
    private Integer revision;
}
package org.flowengine.hr.application.payroll.cmd;

import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.math.BigDecimal;

/**
 * 参保登记新增/修改入参（前端 HrSocialEnrollment，types/api/hr/payroll.ts L53-60）。
 * 20261117-chenweihua：create 应用层幂等（FR-PAY-06 口径：同员工在缴参保查重，
 * social-enrollment.vue resolveEnroll「该员工已有在缴参保记录，请先停缴」）；基数经 socialBaseClamp
 * 按方案上下限钳制落库（TC-PAY-03）；endMonth 空串=在缴原样存取不转 null（T1 COMMENT 口径）。
 * userId/schemeId/startMonth 创建后不可迁移（换方案走停缴+重新登记，历史参保保留）。revision 可缺省（B4-T4：冻结 DTO 无 revision，服务回退先读值，乐观锁语义不变）。
 */
@Data
public class HrSocialEnrollmentCmd implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /** 主键（修改必带） */
    private Long id;

    /** 员工 sys_user.user_id（创建必填，仅在职；不可修改） */
    private Long userId;

    /** 社保方案 hr_social_scheme.id（创建必填；不可修改） */
    private Long schemeId;

    /** 参保基数（元；创建必填有效数字，落库前按方案上下限钳位） */
    private BigDecimal base;

    /** 起缴月 yyyy-MM（创建必填；不可修改） */
    private String startMonth;

    /** 停缴月 yyyy-MM（空串=在缴；修改时非空须为有效年月且不早于起缴月；创建恒落 ''） */
    private String endMonth;

    /** 备注 */
    private String remark;

    /** 乐观锁版本号：可缺省（回退先读值），显式携带则校验 */
    private Integer revision;
}

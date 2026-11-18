package org.flowengine.hr.application.payroll.cmd;

import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.math.BigDecimal;

/**
 * 个税专项附加扣除申报新增/修改入参（前端 HrTaxDeduction，types/api/hr/payroll.ts L62-69）。
 * 20261117-chenweihua：kind 7 类中文枚举白名单逐字（契约冻结）；同员工同类同年唯一（编辑排除自身）；
 * 月度扣除额 >0（round2 后判正，照 B1-T6 Nit-B 先例防亚分位 0.00 落库）；
 * 编辑变更申报口径（kind/monthlyAmount/year）reviewed 重置待重审（tax-deduction.vue resolveDraft 口径，
 * 核算只消费 reviewed 记录）；仅改 reviewed（审核 toggle）不触发重置。userId 创建后不可迁移。revision 可缺省（B4-T4：冻结 DTO 无 revision，服务回退先读值，乐观锁语义不变）。
 */
@Data
public class HrTaxDeductionCmd implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /** 主键（修改必带） */
    private Long id;

    /** 员工 sys_user.user_id（创建必填，仅在职；不可修改） */
    private Long userId;

    /** 扣除类别（7 类中文枚举白名单：子女教育/继续教育/大病医疗/住房贷款利息/住房租金/赡养老人/3岁以下婴幼儿照护） */
    private String kind;

    /** 月度扣除额（元；须为大于 0 的有效数字，round2 到分） */
    private BigDecimal monthlyAmount;

    /** 扣除年度（1970~2100；累计预扣按年度口径跨年重置） */
    private Integer year;

    /** HR 审核标记（创建恒 false；修改仅在申报口径未变时生效——审核 toggle 路径） */
    private Boolean reviewed;

    /** 备注 */
    private String remark;

    /** 乐观锁版本号：可缺省（回退先读值），显式携带则校验 */
    private Integer revision;
}

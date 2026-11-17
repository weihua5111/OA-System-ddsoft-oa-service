package org.flowengine.hr.application.payroll.cmd;

import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.math.BigDecimal;

/**
 * 社保公积金方案新增/修改入参（前端 HrSocialScheme，types/api/hr/payroll.ts L39-51）。
 * 20261117-chenweihua：DTO 嵌套 {unit, personal} 拍平为 *_unit/*_personal（照 schema V20261117_08
 * COMMENT，injury/maternity 仅 unit 个人不缴）；比率 0-1 小数（numeric(8,4)）；
 * 同城市同年度唯一（social-scheme.vue saveScheme「该城市该年度已有社保方案」同口径，服务层前置查重）。
 * 修改必带 revision。
 */
@Data
public class HrSocialSchemeCmd implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /** 主键（修改必带） */
    private Long id;

    /** 参保城市（创建必填） */
    private String city;

    /** 生效年度（创建必填，1970~2100） */
    private Integer year;

    /** 养老保险单位比例（契约 pension.unit，0-1 小数） */
    private BigDecimal pensionUnit;

    /** 养老保险个人比例（契约 pension.personal，0-1 小数） */
    private BigDecimal pensionPersonal;

    /** 医疗保险单位比例（契约 medical.unit，0-1 小数） */
    private BigDecimal medicalUnit;

    /** 医疗保险个人比例（契约 medical.personal，0-1 小数） */
    private BigDecimal medicalPersonal;

    /** 失业保险单位比例（契约 unemployment.unit，0-1 小数） */
    private BigDecimal unemploymentUnit;

    /** 失业保险个人比例（契约 unemployment.personal，0-1 小数） */
    private BigDecimal unemploymentPersonal;

    /** 工伤保险单位比例（契约 injury.unit，0-1 小数，个人不缴） */
    private BigDecimal injuryUnit;

    /** 生育保险单位比例（契约 maternity.unit，0-1 小数，个人不缴） */
    private BigDecimal maternityUnit;

    /** 公积金单位比例（契约 housingFund.unit，0-1 小数） */
    private BigDecimal housingFundUnit;

    /** 公积金个人比例（契约 housingFund.personal，0-1 小数） */
    private BigDecimal housingFundPersonal;

    /** 参保基数下限（元；非负，round2 到分） */
    private BigDecimal baseMin;

    /** 参保基数上限（元；非负且不低于下限，round2 到分） */
    private BigDecimal baseMax;

    /** 备注 */
    private String remark;

    /** 乐观锁版本号：修改必带 */
    private Integer revision;
}

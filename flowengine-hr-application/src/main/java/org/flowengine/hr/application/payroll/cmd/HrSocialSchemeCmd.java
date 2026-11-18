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
 * revision 可缺省（B4-T4：冻结 DTO 无 revision，服务回退先读值，乐观锁语义不变）。
 *
 * <p>20261117-chenweihua B4-T4：入参双形状——冻结 DTO 嵌套键（pension/medical/unemployment/
 * injury/maternity/housingFund，social-scheme.vue toScheme L145-159 实际提交形状）经下方嵌套
 * 属性承接；拍平键（pensionUnit…，表单模型键 L61-70）经既有同名属性直落（别名兼容语义的落点：
 * 嵌套对象键无法用 @JsonAlias 别名到标量键，故双形状以「嵌套属性 + 拍平同名属性」并存承接）。
 * 服务层嵌套优先分解落拍平实体列（null=不改，先读后改口径不变）。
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

    /** 养老保险嵌套比率（契约 pension:{unit, personal}，嵌套优先于拍平键） */
    private RatePair pension;

    /** 医疗保险嵌套比率（契约 medical:{unit, personal}） */
    private RatePair medical;

    /** 失业保险嵌套比率（契约 unemployment:{unit, personal}） */
    private RatePair unemployment;

    /** 工伤保险嵌套比率（契约 injury:{unit}，个人不缴） */
    private UnitOnly injury;

    /** 生育保险嵌套比率（契约 maternity:{unit}，个人不缴） */
    private UnitOnly maternity;

    /** 公积金嵌套比率（契约 housingFund:{unit, personal}） */
    private RatePair housingFund;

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

    /** 乐观锁版本号：可缺省（回退先读值），显式携带则校验 */
    private Integer revision;

    /** 单位+个人比率对（DTO 嵌套入参形状；null 分量=不改，服务层分解） */
    @Data
    public static class RatePair implements Serializable {

        @Serial
        private static final long serialVersionUID = 1L;

        private BigDecimal unit;

        private BigDecimal personal;
    }

    /** 仅单位比率（injury/maternity 嵌套入参形状） */
    @Data
    public static class UnitOnly implements Serializable {

        @Serial
        private static final long serialVersionUID = 1L;

        private BigDecimal unit;
    }
}

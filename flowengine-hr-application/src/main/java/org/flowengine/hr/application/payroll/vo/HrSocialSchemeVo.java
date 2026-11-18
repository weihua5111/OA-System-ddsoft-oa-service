package org.flowengine.hr.application.payroll.vo;

import lombok.Data;
import org.flowengine.hr.domain.common.HrNumberSerializer;
import org.flowengine.hr.domain.payroll.entity.HrSocialScheme;
import tools.jackson.databind.annotation.JsonSerialize;
import tools.jackson.databind.ser.std.ToStringSerializer;

import java.io.Serial;
import java.io.Serializable;
import java.math.BigDecimal;

/**
 * 社保公积金方案出参（契约 HrSocialScheme，types/api/hr/payroll.ts L39-51，嵌套形状）。
 * 20261117-chenweihua B4-T4：实体为拍平 10 比率列（B2-T1 裁决，schema V20261117_08），
 * 冻结 DTO 是嵌套 {unit, personal}——别名无法改形状（b4-t4-contract-report §3.2），
 * 照 HrPayrollRunVo/HrContractVo 先例在 Controller 边界做 entity→VO 只读投影
 * （应用服务/仓储签名不动，既有单测零改动）。social-scheme.vue pairText(s.pension)（L36/L41）
 * 消费嵌套键，出参键集与 DTO 全等：id/city/year/pension/medical/unemployment/injury/maternity/
 * housingFund/baseMin/baseMax，不扩 revision/remark（DTO 无此二键，契约不扩字段）。
 * injury/maternity 仅 {unit}（个人不缴）。
 *
 * <p>数值口径：比率/基数/year 经 HrNumberSerializer 按 JSON number 出参（DTO number；
 * 前端 AMOUNT_FIELDS 归一只覆盖拍平键，嵌套串型无人归一，故出参侧闭合）；
 * id 雪花 Long 仍 ToStringSerializer 字符串出参（DTO id:string，防 JS 精度丢失）。
 */
@Data
public class HrSocialSchemeVo implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /** 主键（字符串出参防前端精度丢失，DTO id:string） */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long id;

    /** 参保城市 */
    private String city;

    /** 生效年度（DTO number） */
    @JsonSerialize(using = HrNumberSerializer.class)
    private Integer year;

    /** 养老保险 {unit, personal} */
    private RatePair pension;

    /** 医疗保险 {unit, personal} */
    private RatePair medical;

    /** 失业保险 {unit, personal} */
    private RatePair unemployment;

    /** 工伤保险 {unit}（个人不缴） */
    private UnitOnly injury;

    /** 生育保险 {unit}（个人不缴） */
    private UnitOnly maternity;

    /** 公积金 {unit, personal} */
    private RatePair housingFund;

    /** 参保基数下限（元，DTO number） */
    @JsonSerialize(using = HrNumberSerializer.class)
    private BigDecimal baseMin;

    /** 参保基数上限（元，DTO number） */
    @JsonSerialize(using = HrNumberSerializer.class)
    private BigDecimal baseMax;

    /** 单位+个人比率对（DTO 嵌套形状，number 出参） */
    @Data
    public static class RatePair implements Serializable {

        @Serial
        private static final long serialVersionUID = 1L;

        @JsonSerialize(using = HrNumberSerializer.class)
        private BigDecimal unit;

        @JsonSerialize(using = HrNumberSerializer.class)
        private BigDecimal personal;

        public static RatePair of(BigDecimal unit, BigDecimal personal) {
            RatePair p = new RatePair();
            p.setUnit(unit);
            p.setPersonal(personal);
            return p;
        }
    }

    /** 仅单位比率（injury/maternity，DTO 嵌套形状） */
    @Data
    public static class UnitOnly implements Serializable {

        @Serial
        private static final long serialVersionUID = 1L;

        @JsonSerialize(using = HrNumberSerializer.class)
        private BigDecimal unit;

        public static UnitOnly of(BigDecimal unit) {
            UnitOnly u = new UnitOnly();
            u.setUnit(unit);
            return u;
        }
    }

    /** 实体拍平列 → 嵌套 VO（只读投影，无副作用；null 比率原样透传不臆造 0） */
    public static HrSocialSchemeVo from(HrSocialScheme e) {
        HrSocialSchemeVo vo = new HrSocialSchemeVo();
        vo.setId(e.getId());
        vo.setCity(e.getCity());
        vo.setYear(e.getYear());
        vo.setPension(RatePair.of(e.getPensionUnit(), e.getPensionPersonal()));
        vo.setMedical(RatePair.of(e.getMedicalUnit(), e.getMedicalPersonal()));
        vo.setUnemployment(RatePair.of(e.getUnemploymentUnit(), e.getUnemploymentPersonal()));
        vo.setInjury(UnitOnly.of(e.getInjuryUnit()));
        vo.setMaternity(UnitOnly.of(e.getMaternityUnit()));
        vo.setHousingFund(RatePair.of(e.getHousingFundUnit(), e.getHousingFundPersonal()));
        vo.setBaseMin(e.getBaseMin());
        vo.setBaseMax(e.getBaseMax());
        return vo;
    }
}
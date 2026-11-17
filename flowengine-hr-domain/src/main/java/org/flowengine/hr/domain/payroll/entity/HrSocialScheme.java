package org.flowengine.hr.domain.payroll.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.fasterxml.jackson.annotation.JsonIgnore;
import lombok.Data;
import lombok.experimental.Accessors;
import tools.jackson.databind.annotation.JsonSerialize;
import tools.jackson.databind.ser.std.ToStringSerializer;

import java.io.Serial;
import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 社保公积金方案（表 hr_social_scheme，V20261117_08）。
 * 20261117-chenweihua：参保城市×生效年度；比率 0~1 小数（numeric(8,4)，如养老 0.16/0.08、公积金 0.12），
 * DTO 嵌套 {unit, personal} 拍平为 *_unit/*_personal 列（injury/maternity 仅 unit，个人不缴）；
 * baseMin/baseMax 为参保基数上下限（元），基数钳位 TC-PAY-03 U8/U9 边界。
 *
 * <p>实体直映（@TableName/@TableId ASSIGN_ID，照模块脚手架口径）；
 * id 雪花 Long + ToStringSerializer 字符串出参；JSON 整块 text 列用 String；
 * date 列 LocalDate、timestamp 列 LocalDateTime、numeric 列 BigDecimal、boolean 列 Boolean。
 */
@Data
@Accessors(chain = true)
@TableName("hr_social_scheme")
public class HrSocialScheme implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /** 主键（雪花 ID，应用层生成，序列化为字符串避免前端精度丢失） */
    @TableId(type = IdType.ASSIGN_ID)
    @JsonSerialize(using = ToStringSerializer.class)
    private Long id;

    /** 参保城市（北京/上海等） */
    private String city;

    /** 生效年度 */
    private Integer year;

    /** 养老保险单位比例（契约 pension.unit，0~1 小数如 0.16） */
    private BigDecimal pensionUnit;

    /** 养老保险个人比例（契约 pension.personal，如 0.08） */
    private BigDecimal pensionPersonal;

    /** 医疗保险单位比例（契约 medical.unit；北京生育并入医疗故含生育口径） */
    private BigDecimal medicalUnit;

    /** 医疗保险个人比例（契约 medical.personal） */
    private BigDecimal medicalPersonal;

    /** 失业保险单位比例（契约 unemployment.unit） */
    private BigDecimal unemploymentUnit;

    /** 失业保险个人比例（契约 unemployment.personal） */
    private BigDecimal unemploymentPersonal;

    /** 工伤保险单位比例（契约 injury.unit，个人不缴无 personal） */
    private BigDecimal injuryUnit;

    /** 生育保险单位比例（契约 maternity.unit，个人不缴；北京并入医疗为 0） */
    private BigDecimal maternityUnit;

    /** 公积金单位比例（契约 housingFund.unit，北京 0.12 / 上海 0.07 演示值） */
    private BigDecimal housingFundUnit;

    /** 公积金个人比例（契约 housingFund.personal） */
    private BigDecimal housingFundPersonal;

    /** 参保基数下限（元；低于下限按下限钳位，TC-PAY-03 U8 边界） */
    private BigDecimal baseMin;

    /** 参保基数上限（元；高于上限按上限钳位，TC-PAY-03 U9 边界） */
    private BigDecimal baseMax;

    /** 备注 */
    private String remark;

    /** 逻辑删除标志（0 存在 1 删除；显式 UPDATE，不用 @TableLogic） */
    @JsonIgnore
    private String delFlag;

    /** 租户 id */
    @JsonIgnore
    private String tenantId;

    /** 乐观锁版本号：修改必带，仓储显式 WHERE revision 且 SET revision+1（不用 @Version） */
    private Integer revision;

    @JsonIgnore
    private String createBy;

    @JsonIgnore
    private LocalDateTime createTime;

    @JsonIgnore
    private String updateBy;

    @JsonIgnore
    private LocalDateTime updateTime;
}

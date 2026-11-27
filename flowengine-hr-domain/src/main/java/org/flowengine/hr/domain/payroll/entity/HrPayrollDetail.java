package org.flowengine.hr.domain.payroll.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.fasterxml.jackson.annotation.JsonIgnore;
import lombok.Data;
import lombok.experimental.Accessors;
import org.flowengine.hr.domain.common.JsonBlockDeserializer;
import org.flowengine.hr.domain.common.JsonBlockSerializer;
import tools.jackson.databind.annotation.JsonDeserialize;
import tools.jackson.databind.annotation.JsonSerialize;
import tools.jackson.databind.ser.std.ToStringSerializer;

import java.io.Serial;
import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 薪酬核算明细（表 hr_payroll_detail，V20261117_08）。
 * 20261117-chenweihua：核算单×员工逐人一条（未删除内 run_id+user_id 部分唯一索引）；
 * 工资条=本人明细+计税过程（hr:pay:payslip 本人强制）；net=gross-socialPersonal-housingFundPersonal-tax-otherDeduction；
 * taxProcess/items 为 JSON 整块 text；签收字段照冻结 DTO receipt:boolean + receiptTime（需求说明措辞 sign_* 不建列）。
 *
 * <p>实体直映（@TableName/@TableId ASSIGN_ID，照模块脚手架口径）；
 * id 雪花 Long + ToStringSerializer 字符串出参（Long 外键同）；JSON 整块 text 列用 String；
 * date 列 LocalDate、timestamp 列 LocalDateTime、numeric 列 BigDecimal、boolean 列 Boolean。
 */
@Data
@Accessors(chain = true)
@TableName("hr_payroll_detail")
public class HrPayrollDetail implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /** 主键（雪花 ID，应用层生成，序列化为字符串避免前端精度丢失） */
    @TableId(type = IdType.ASSIGN_ID)
    @JsonSerialize(using = ToStringSerializer.class)
    private Long id;

    /** 所属核算单 hr_payroll_run.id（未删除内 run_id+user_id 唯一，部分索引） */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long runId;

    /** 员工 sys_user.user_id */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long userId;

    /** 应发合计（元；earning 项合计） */
    private BigDecimal gross;

    /** 社保个人合计（元；养老+医疗+失业个人部分，不含公积金） */
    private BigDecimal socialPersonal;

    /** 公积金个人（元） */
    private BigDecimal housingFundPersonal;

    /** 本期个税预扣（元；累计预扣法 本期=累计税-已预缴 钳 0） */
    private BigDecimal tax;

    /** 其他扣款（元；奖惩等，演示种子为 0） */
    private BigDecimal otherDeduction;

    /** 实发（元；=gross-social_personal-housing_fund_personal-tax-other_deduction） */
    private BigDecimal net;

    /** 计税过程 JSON 整块文本（契约 taxProcess：cumulativeIncome/cumulativeDeduction/cumulativeTaxable/rate/quickDeduction/cumulativeTax/prepaid），逐人留痕可展开 */
    @JsonSerialize(using = JsonBlockSerializer.class)
    @JsonDeserialize(using = JsonBlockDeserializer.class)
    private String taxProcess;

    /** 薪资项快照 JSON 整块文本（契约 items [{name, amount, source}]；扣款项以负数入 items） */
    @JsonSerialize(using = JsonBlockSerializer.class)
    @JsonDeserialize(using = JsonBlockDeserializer.class)
    private String items;

    /** 工资条是否签收（契约 receipt:boolean；需求说明措辞 sign_status 以冻结 DTO 为准落本列） */
    private Boolean receipt;

    /** 签收时刻 yyyy-MM-dd HH:mm:ss（契约 receiptTime；未签收 DTO 空串落 null 应用层互映射） */
    private LocalDateTime receiptTime;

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

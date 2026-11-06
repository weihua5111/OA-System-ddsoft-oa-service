package org.flowengine.admin.domain.model.business.entity;

import com.baomidou.mybatisplus.annotation.FieldFill;
import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import lombok.experimental.Accessors;

import java.io.Serial;
import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * 合同纠纷案件实体
 *
 * <p>20261106-chenweihua 字段与方案 §5 WP03 表列逐一对应，involved_parties 为对象数组
 * JSON 串（前端负责序列化，数据库只存原文不进实体翻译）。dispute_type / case_status /
 * current_stage 码值中文名由 {@code SysContractDisputeAppService} 现算返回，不建列。</p>
 */
@Data
@Accessors(chain = true)
@TableName("sys_contract_dispute")
public class SysContractDispute implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /** 纠纷类型：协商 */
    public static final String TYPE_NEGOTIATION = "negotiation";

    /** 纠纷类型：诉讼 */
    public static final String TYPE_LITIGATION = "litigation";

    /** 纠纷类型：仲裁 */
    public static final String TYPE_ARBITRATION = "arbitration";

    /** 纠纷类型：调解 */
    public static final String TYPE_MEDIATION = "mediation";

    /** 纠纷类型：其他 */
    public static final String TYPE_OTHER = "other";

    /** 案件状态：协商中 */
    public static final String CASE_NEGOTIATING = "negotiating";

    /** 案件状态：诉讼中 */
    public static final String CASE_LITIGATING = "litigating";

    /** 案件状态：仲裁中 */
    public static final String CASE_ARBITRATING = "arbitrating";

    /** 案件状态：已结案 */
    public static final String CASE_CLOSED = "closed";

    /** 案件状态：已撤诉 */
    public static final String CASE_WITHDRAWN = "withdrawn";

    /** 当前阶段：立案 / 开庭 / 判决 / 执行 / 结案 */
    public static final String STAGE_FILING = "filing";
    public static final String STAGE_HEARING = "hearing";
    public static final String STAGE_JUDGMENT = "judgment";
    public static final String STAGE_EXECUTION = "execution";
    public static final String STAGE_CLOSED = "closed";

    @TableId(type = IdType.ASSIGN_ID)
    private Long id;

    private Long contractId;

    /** 纠纷编号：LF + yyyyMMdd + 3 位流水 */
    private String disputeNo;

    /** negotiation|litigation|arbitration|mediation|other */
    private String disputeType;

    private String disputeReason;

    /** 争议金额 */
    private BigDecimal disputeAmount;

    /** 涉事当事人（对象数组 JSON 串：[{name,role,contact}]） */
    private String involvedParties;

    /** negotiating|litigating|arbitrating|closed|withdrawn */
    private String caseStatus;

    /** filing|hearing|judgment|execution|closed */
    private String currentStage;

    /** 法院或仲裁机构 */
    private String courtOrArbitration;

    /** 案号 */
    private String caseNumber;

    private LocalDate filingDate;
    private LocalDate hearingDate;
    private Long handlerId;
    private String handlerName;
    private String lawyer;

    /** 律师费 */
    private BigDecimal lawyerFee;

    @TableField(fill = FieldFill.INSERT)
    private String createBy;

    @TableField(fill = FieldFill.INSERT)
    private LocalDateTime createTime;

    @TableField(fill = FieldFill.INSERT_UPDATE)
    private String updateBy;

    @TableField(fill = FieldFill.INSERT_UPDATE)
    private LocalDateTime updateTime;

    @TableLogic
    private String delFlag;

    private String remark;

    // ==================== 派生字段（不入库） ====================

    /** 纠纷类型中文名 */
    @TableField(exist = false)
    private String disputeTypeName;

    /** 案件状态中文名 */
    @TableField(exist = false)
    private String caseStatusName;

    /** 当前阶段中文名 */
    @TableField(exist = false)
    private String currentStageName;
}
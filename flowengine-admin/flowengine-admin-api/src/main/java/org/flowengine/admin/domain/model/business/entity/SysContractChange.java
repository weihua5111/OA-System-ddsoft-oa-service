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
import java.time.LocalDateTime;
import java.util.List;

/**
 * 合同变更申请实体（前端 {@code ChangeItem}）
 *
 * <p>20261104-chenweihua diffList 是 exist = false 的派生字段：只有变更详情接口需要差异明细，
 * 列表接口带上它就得为每张变更单再查一次子表（N+1）。详情单独走一次 IN 查询装配。</p>
 */
@Data
@Accessors(chain = true)
@TableName("sys_contract_change")
public class SysContractChange implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /** 草稿：可改可删，未进入审批 */
    public static final String STATUS_DRAFT = "draft";

    /** 待审批 */
    public static final String STATUS_PENDING = "pending";

    public static final String STATUS_APPROVED = "approved";

    public static final String STATUS_REJECTED = "rejected";

    @TableId(type = IdType.ASSIGN_ID)
    private Long id;

    private Long contractId;
    private String changeNo;

    /** amount/period/term/party/other */
    private String changeType;

    private String title;
    private String content;
    private String reason;
    private String originalValue;
    private String newValue;

    /** 金额变更额，减额时为负 */
    private BigDecimal amountChange;

    /** draft/pending/approved/rejected */
    private String status;

    private Long applicantId;
    private String applicantName;
    private LocalDateTime applyTime;
    private Long approverId;
    private String approverName;
    private LocalDateTime approveTime;
    private String approveComment;

    @TableField(exist = false)
    private String changeTypeName;

    @TableField(exist = false)
    private String statusName;

    /** 差异明细，仅详情接口装配 */
    @TableField(exist = false)
    private List<SysContractChangeDiff> diffList;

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
}

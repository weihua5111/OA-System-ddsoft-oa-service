package org.flowengine.partner.domain.entity;

import com.fasterxml.jackson.annotation.JsonIgnore;
import lombok.Data;
import lombok.experimental.Accessors;
import org.flowengine.common.core.exception.ServiceException;
import tools.jackson.databind.annotation.JsonSerialize;
import org.flowengine.partner.domain.common.PartnerNumberSerializer;
import tools.jackson.databind.ser.std.ToStringSerializer;

import java.io.Serial;
import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 订单变更申请（履约域，契约 02 §2.3 / 附录 A.100.3，真源 demo/fulfillment.ts OrderChange）。
 *
 * <p>审批通过后按类型回写订单（qty/price 改首行并重算总额，delivery 改承诺交期），
 * 订单 version +1。{@code before}/{@code after} 为文本快照（PO 列名 before_val/after_val，
 * 因 before/after 为 SQL 关键字）。owner/dept 随所属订单继承。
 */
@Data
@Accessors(chain = true)
public class FePartnerOrderChange implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @JsonSerialize(using = ToStringSerializer.class)
    private Long id;
    @JsonSerialize(using = ToStringSerializer.class)
    private Long poId;
    /** qty/price/delivery */
    private String type;
    /** 变更前的值（文本快照） */
    private String before;
    /** 变更后的值（数量/单价填数字，交期填 yyyy-MM-dd） */
    private String after;
    private String reason;
    /** pending/approved/rejected */
    private String status;
    private String applicant;
    /** 申请日期 yyyy-MM-dd */
    private String appliedAt;
    private String approver;
    @JsonSerialize(using = ToStringSerializer.class)
    private Long ownerId;
    private String ownerName;
    @JsonSerialize(using = ToStringSerializer.class)
    private Long deptId;
    private String deptName;
    @JsonSerialize(using = PartnerNumberSerializer.class)
    private Integer version;
    private String remark;

    @JsonIgnore
    private String delFlag;
    @JsonIgnore
    private String tenantId;
    @JsonIgnore
    private String createBy;
    @JsonIgnore
    private LocalDateTime createTime;
    @JsonIgnore
    private String updateBy;
    @JsonIgnore
    private LocalDateTime updateTime;

    // ==================== 领域规则（原履约应用服务私有方法，行为与文案逐字不变） ====================

    /**
     * 变更后数值校验（qty/price 审批回写用）：trim 后解析，负数或非数值均报固定文案。
     * after 为 null 时抛 NullPointerException —— 与搬迁前一致（applyChange 保证 after 非空，
     * 库内 null 属脏数据，不做静默兜底）。
     */
    public BigDecimal parseAfterNumber() {
        try {
            BigDecimal num = new BigDecimal(after.trim());
            if (num.compareTo(BigDecimal.ZERO) < 0) {
                throw new ServiceException("变更后的数值无效，变更未回写订单");
            }
            return num;
        } catch (NumberFormatException e) {
            throw new ServiceException("变更后的数值无效，变更未回写订单");
        }
    }
}
package org.flowengine.partner.infrastructure.persistence;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.baomidou.mybatisplus.annotation.Version;
import lombok.Data;
import lombok.experimental.Accessors;

import java.io.Serial;
import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * fe_partner_sample_check 持久化对象（仅 infrastructure 可见，契约 00 §4）。
 */
@Data
@Accessors(chain = true)
@TableName("fe_partner_sample_check")
public class FePartnerSampleCheckPO implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @TableId(type = IdType.ASSIGN_ID)
    private Long id;
    private String sampleNo;
    private Long partnerId;
    private String name;
    private String category;
    private String spec;
    private BigDecimal quantity;
    private String processNote;
    private String submittedBy;
    private LocalDate submittedAt;
    private Integer round;
    private Long prevId;
    private String status;
    private String inspector;
    private LocalDate startedAt;
    private LocalDate concludedAt;
    private String reportUrl;
    private String failReason;
    private BigDecimal score;
    private String note;
    private String cancelOperator;
    private LocalDate cancelledAt;
    private String cancelReason;
    private Long ownerId;
    private String ownerName;
    private Long deptId;
    private String deptName;
    private String delFlag;
    @Version
    private Integer version;
    private String tenantId;
    private String createBy;
    private LocalDateTime createTime;
    private String updateBy;
    private LocalDateTime updateTime;
    private String remark;
}
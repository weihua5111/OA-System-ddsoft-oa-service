package org.flowengine.partner.procurement.infrastructure.persistence;

import com.baomidou.mybatisplus.annotation.FieldStrategy;
import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.baomidou.mybatisplus.annotation.Version;
import lombok.Data;
import lombok.experimental.Accessors;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 投标持久化对象（fe_tender_bid，迁移 58）。20261117-chenweihua：唯一带 @Version 的核心资源（递交递增 + 乐观锁）。
 * encrypted_at/submitted_at timestamp；clarifications text JSON；reject_reason 可清空 ⇒ ALWAYS。零 XML、零裸 SQL。
 */
@Data
@Accessors(chain = true)
@TableName("fe_tender_bid")
public class FeTenderBidPO {

    @TableId(type = IdType.ASSIGN_ID)
    private Long id;
    private Long registrationId;
    private Long projectId;
    private Long lotId;
    private Long supplierId;
    private String techFile;
    private String bizFile;
    private LocalDateTime encryptedAt;
    private LocalDateTime submittedAt;
    @Version
    private Integer version;
    private String status;
    private BigDecimal quoteAmount;
    private String clarifications;
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private String rejectReason;
    private String remark;
    private String delFlag;
    private String tenantId;
    private String createBy;
    private LocalDateTime createTime;
    private String updateBy;
    private LocalDateTime updateTime;
}
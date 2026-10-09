package org.flowengine.reservation.infrastructure.persistence;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import lombok.experimental.Accessors;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * 20261009-chenweihua
 * FeRsvOrder 持久化对象（fe_rsv_order）。
 * 规范 §5.3：表映射注解只允许出现在 infrastructure 侧 PO，领域实体保持零 MyBatis 依赖的纯 POJO。
 */
@Data
@Accessors(chain = true)
@TableName("fe_rsv_order")
public class FeRsvOrderPO {

    @TableId(type = IdType.ASSIGN_ID)
    private Long id;

    private String orderNo;

    private Long serviceId;

    private Long sceneId;

    private String bizForm;

    private Long portalId;

    private Long assetId;

    private Long parentOrderId;

    private Long externalApplicantId;

    private String serviceNameSnapshot;

    private String serviceType;

    private Long applicantUserId;

    private String applicantName;

    private Long applicantDeptId;

    private String applicantPhone;

    private String applicantType;

    private Long resourceId;

    private Long assigneeUserId;

    private String providerNameSnapshot;

    private Long providerDeptId;

    private Long slotId;

    private LocalDate slotDate;

    private LocalDateTime startTime;

    private LocalDateTime endTime;

    private Integer quantity;

    private String status;

    private Integer currentStep;

    private String priority;

    private String approvalStatus;

    private String approvalOpinion;

    private Long applyFormId;

    private Integer applyFormVersion;

    private String applyFormContent;

    private String applyData;

    private String dispatchMode;

    private String dispatchSource;

    private String dispatchStatus;

    private String payStatus;

    private BigDecimal payAmount;

    private String checkinCode;

    private LocalDateTime checkinTime;

    private LocalDateTime actualStartTime;

    private LocalDateTime actualEndTime;

    private String noshowFlag;

    private String cancelType;

    private String cancelReason;

    private String rejectReason;

    private LocalDateTime cancelTime;

    private Long cancelBy;

    private LocalDateTime slaFirstResponseDue;

    private LocalDateTime slaResolveDue;

    private String slaWarned;

    private String source;

    private Integer version;

    private String delFlag;

    private Long createBy;

    private LocalDateTime createTime;

    private Long updateBy;

    private LocalDateTime updateTime;

}

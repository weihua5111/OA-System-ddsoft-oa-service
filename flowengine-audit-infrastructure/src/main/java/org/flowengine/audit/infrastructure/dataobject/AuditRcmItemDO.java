package org.flowengine.audit.infrastructure.dataobject;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/** 表 audit_rcm_item 的持久化对象。 */
@Data
@TableName("audit_rcm_item")
public class AuditRcmItemDO {

    @TableId(type = IdType.INPUT)
    private String id;
    private String orgId;
    private String rcmId;
    private String riskId;
    private String riskCode;
    private String riskName;
    private String controlId;
    private String controlCode;
    private String controlName;
    private String controlObjective;
    private String controlActivity;
    private String frequency;
    private Integer keyControl;
    private String testProcedure;
    private String testMethod;
    private String ownerDept;
    private String ownerPost;
    private String systemName;
    private Integer walkthroughRequired;
    private Integer sort;
    private String createdBy;
    private LocalDateTime createdAt;
    private String updatedBy;
    private LocalDateTime updatedAt;
    private Integer version;
    private Integer isDeleted;
}
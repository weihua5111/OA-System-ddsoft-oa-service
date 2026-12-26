package org.flowengine.audit.infrastructure.dataobject;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/** 表 audit_std_handbook_item 的持久化对象。 */
@Data
@TableName("audit_std_handbook_item")
public class AuditStdHandbookItemDO {

    @TableId(type = IdType.INPUT)
    private String id;
    private String orgId;
    private String handbookId;
    private String serialNo;
    private String bizNodeId;
    private String bizNodeName;
    private String bizPath;
    private String level1Biz;
    private String level2Biz;
    private String bizItemName;
    private String policyRuleText;
    private String icGuidelineText;
    private String complianceText;
    private String riskCategoryText;
    private String hiddenPartText;
    private String requirementText;
    private Integer keyControlFlag;
    private String sourceType;
    private String status;
    private String snapshotHash;
    private Integer sort;
    private String createdBy;
    private LocalDateTime createdAt;
    private String updatedBy;
    private LocalDateTime updatedAt;
    private Integer version;
    private Integer isDeleted;
}

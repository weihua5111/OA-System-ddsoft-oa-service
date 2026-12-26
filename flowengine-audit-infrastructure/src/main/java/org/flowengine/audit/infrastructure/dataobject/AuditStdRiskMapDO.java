package org.flowengine.audit.infrastructure.dataobject;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/** 表 audit_std_risk_map 的持久化对象。 */
@Data
@TableName("audit_std_risk_map")
public class AuditStdRiskMapDO {

    @TableId(type = IdType.INPUT)
    private String id;
    private String orgId;
    private String code;
    private String name;
    private String parentId;
    private String path;
    private Integer level;
    private String sourceType;
    private String sourceRaw;
    private String bizNodeId;
    private String description;
    private String riskId;
    private String status;
    private Integer sort;
    private String remark;
    private String createdBy;
    private LocalDateTime createdAt;
    private String updatedBy;
    private LocalDateTime updatedAt;
    private Integer version;
    private Integer isDeleted;
}

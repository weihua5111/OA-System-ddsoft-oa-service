package org.flowengine.audit.infrastructure.dataobject;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/** 表 audit_process_narrative 的持久化对象。 */
@Data
@TableName("audit_process_narrative")
public class AuditProcessNarrativeDO {

    @TableId(type = IdType.INPUT)
    private String id;
    private String orgId;
    private String processId;
    private Integer seq;
    private String narrative;
    private String riskPoints;
    private String controlPoints;
    private String riskIds;
    private String controlIds;
    private String riskNames;
    private String controlNames;
    private String createdBy;
    private LocalDateTime createdAt;
    private String updatedBy;
    private LocalDateTime updatedAt;
    private Integer version;
    private Integer isDeleted;
}

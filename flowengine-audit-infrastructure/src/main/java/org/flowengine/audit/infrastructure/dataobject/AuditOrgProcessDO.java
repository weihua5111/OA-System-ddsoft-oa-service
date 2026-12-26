package org.flowengine.audit.infrastructure.dataobject;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/** 表 audit_org_process 的持久化对象。 */
@Data
@TableName("audit_org_process")
public class AuditOrgProcessDO {

    @TableId(type = IdType.INPUT)
    private String id;
    private String orgId;
    private String orgName;
    private String code;
    private String name;
    private String businessLine;
    private String flowChartFile;
    private String flowChartUrl;
    private String keyNodes;
    private String inputDesc;
    private String outputDesc;
    private String involvedSystems;
    private String ownerId;
    private String ownerName;
    private Integer versionNo;
    private String status;
    private String remark;
    private String createdBy;
    private LocalDateTime createdAt;
    private String updatedBy;
    private LocalDateTime updatedAt;
    private Integer version;
    private Integer isDeleted;
}

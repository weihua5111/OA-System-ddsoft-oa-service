package org.flowengine.audit.infrastructure.dataobject;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/** 表 audit_rcm 的持久化对象。 */
@Data
@TableName("audit_rcm")
public class AuditRcmDO {

    @TableId(type = IdType.INPUT)
    private String id;
    private String orgId;
    private String orgName;
    private Integer rcmYear;
    private String name;
    private String status;
    private Integer versionNo;
    private Integer itemCount;
    private Integer riskCount;
    private LocalDateTime publishedAt;
    private String publishedBy;
    private String remark;
    private String createdBy;
    private LocalDateTime createdAt;
    private String updatedBy;
    private LocalDateTime updatedAt;
    private Integer version;
    private Integer isDeleted;
}
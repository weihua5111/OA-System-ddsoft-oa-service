package org.flowengine.audit.infrastructure.dataobject;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/** 表 audit_rcm_version 的持久化对象。 */
@Data
@TableName("audit_rcm_version")
public class AuditRcmVersionDO {

    @TableId(type = IdType.INPUT)
    private String id;
    private String rcmId;
    private Integer versionNo;
    private Integer itemCount;
    private String snapshotJson;
    private String publishedBy;
    private LocalDateTime publishedAt;
    private String createdBy;
    private LocalDateTime createdAt;
    private String updatedBy;
    private LocalDateTime updatedAt;
    private Integer version;
    private Integer isDeleted;
}
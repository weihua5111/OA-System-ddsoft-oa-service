package org.flowengine.audit.infrastructure.dataobject;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/** 表 audit_std_handbook 的持久化对象。 */
@Data
@TableName("audit_std_handbook")
public class AuditStdHandbookDO {

    @TableId(type = IdType.INPUT)
    private String id;
    private String orgId;
    private Integer year;
    private Integer versionNo;
    private String title;
    private String status;
    private LocalDateTime publishedAt;
    private String signoffJson;
    private String snapshotHash;
    private String remark;
    private String createdBy;
    private LocalDateTime createdAt;
    private String updatedBy;
    private LocalDateTime updatedAt;
    private Integer version;
    private Integer isDeleted;
}

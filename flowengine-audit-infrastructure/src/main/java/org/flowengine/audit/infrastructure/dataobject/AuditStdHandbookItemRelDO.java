package org.flowengine.audit.infrastructure.dataobject;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/** 表 audit_std_handbook_item_rel 的持久化对象。 */
@Data
@TableName("audit_std_handbook_item_rel")
public class AuditStdHandbookItemRelDO {

    @TableId(type = IdType.INPUT)
    private String id;
    private String orgId;
    private String itemId;
    private String relType;
    private String relId;
    private String relCode;
    private String relName;
    private String createdBy;
    private LocalDateTime createdAt;
    private String updatedBy;
    private LocalDateTime updatedAt;
    private Integer version;
    private Integer isDeleted;
}

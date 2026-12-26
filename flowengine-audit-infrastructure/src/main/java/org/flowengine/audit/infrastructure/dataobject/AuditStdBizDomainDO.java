package org.flowengine.audit.infrastructure.dataobject;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/** 表 audit_std_biz_domain 的持久化对象（tenant_id 由租户拦截器注入，不在 DO 声明）。 */
@Data
@TableName("audit_std_biz_domain")
public class AuditStdBizDomainDO {

    @TableId(type = IdType.INPUT)
    private String id;
    private String orgId;
    private String code;
    private String name;
    private String parentId;
    private String path;
    private Integer level;
    private Integer sort;
    private String domainOwnerId;
    private String domainOwnerName;
    private String status;
    private String remark;
    private String createdBy;
    private LocalDateTime createdAt;
    private String updatedBy;
    private LocalDateTime updatedAt;
    private Integer version;
    private Integer isDeleted;
}

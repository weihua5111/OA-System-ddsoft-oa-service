package org.flowengine.audit.infrastructure.dataobject;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/** 表 audit_operation_log 的持久化对象（只增不改）。 */
@Data
@TableName("audit_operation_log")
public class AuditOperationLogDO {

    @TableId(type = IdType.INPUT)
    private String id;
    private String module;
    private String action;
    private String bizId;
    private String bizCode;
    private String summary;
    private String detailJson;
    private String operator;
    private String operatorName;
    private LocalDateTime createdAt;
}
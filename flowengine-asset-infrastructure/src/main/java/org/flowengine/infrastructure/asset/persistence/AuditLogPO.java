package org.flowengine.infrastructure.asset.persistence;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.fasterxml.jackson.databind.annotation.JsonSerialize;
import com.fasterxml.jackson.databind.ser.std.ToStringSerializer;
import lombok.Data;

import java.time.LocalDateTime;

@Data
@TableName("fe_asset_audit_log")
public class AuditLogPO {

    @TableId(type = IdType.ASSIGN_ID)
    @JsonSerialize(using = ToStringSerializer.class)
    private Long id;
    private String tableName;
    private Long recordId;
    private String action;
    private String changes;
    private Long operator;
    private String operatorName;
    private LocalDateTime operationTime;
    private String tenantId;
    private String delFlag;
    private Long createBy;
    private LocalDateTime createTime;
}

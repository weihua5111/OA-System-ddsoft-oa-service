package org.flowengine.infrastructure.asset.persistence;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.fasterxml.jackson.databind.annotation.JsonSerialize;
import com.fasterxml.jackson.databind.ser.std.ToStringSerializer;
import lombok.Data;
import java.time.LocalDateTime;

/** Append-only 流水：结构上不给 revision 留字段，避免被乐观锁改写。 */
@Data
@TableName("fe_dcim_lifecycle_event")
public class DcimLifecycleEventPO {

    @TableId(type = IdType.ASSIGN_ID)
    @JsonSerialize(using = ToStringSerializer.class)
    private Long id;
    private String tenantId;
    private String delFlag;
    private Long createBy;
    private LocalDateTime createTime;
    private Long updateBy;
    private LocalDateTime updateTime;
    private Long deviceId;
    private String fromStatus;
    private String toStatus;
    private String operator;
    private String reason;
    private LocalDateTime eventTime;
}

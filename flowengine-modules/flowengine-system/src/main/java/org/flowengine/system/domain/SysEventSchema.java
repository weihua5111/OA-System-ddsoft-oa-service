package org.flowengine.system.domain;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;

/** 事件 Schema 注册记录。 */
@Data
@TableName("sys_event_schema")
public class SysEventSchema implements Serializable {
    @Serial
    private static final long serialVersionUID = 1L;
    @TableId(value = "schema_id", type = IdType.AUTO)
    private Long schemaId;
    private String tenantId;
    private String eventType;
    private String version;
    private String schemaJson;
    private String checksum;
    private String status;
    private LocalDateTime createdAt;
}
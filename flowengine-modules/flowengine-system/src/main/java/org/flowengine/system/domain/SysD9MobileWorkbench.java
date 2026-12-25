package org.flowengine.system.domain;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;

/** 移动端与企微工作台投影：承载弱网增量游标与幂等写入留痕。 */
@Data
@TableName("sys_d9_mobile_workbench")
public class SysD9MobileWorkbench implements Serializable {
    @Serial
    private static final long serialVersionUID = 1L;
    @TableId(value = "id", type = IdType.AUTO)
    private Long id;
    private String tenantId;
    private String deviceId;
    private String channel;
    private String entryType;
    private String aggregateId;
    private String title;
    private String payload;
    private String syncCursor;
    private String status;
    private String requestKey;
    private Long createdBy;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}

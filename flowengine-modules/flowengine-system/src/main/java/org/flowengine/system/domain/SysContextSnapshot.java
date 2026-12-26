package org.flowengine.system.domain;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;
import com.baomidou.mybatisplus.annotation.TableField;
import org.flowengine.common.mybatis.handler.JsonbTypeHandler;

/** 上下文快照：页面与 Agent 同语义，权限裁剪后落盘可回放。 */
@Data
@TableName(value = "sys_context_snapshot", autoResultMap = true)
public class SysContextSnapshot implements Serializable {
    @Serial
    private static final long serialVersionUID = 1L;
    @TableId(value = "snapshot_id", type = IdType.AUTO)
    private Long snapshotId;
    private String tenantId;
    private String objectType;
    private String objectId;
    private String purpose;
    private String caller;
    private Integer tokenBudget;
    private Integer tokenUsed;
    @TableField(typeHandler = JsonbTypeHandler.class) private String contentJson;
    private String checksum;
    private Long createdBy;
    private LocalDateTime createdAt;
}
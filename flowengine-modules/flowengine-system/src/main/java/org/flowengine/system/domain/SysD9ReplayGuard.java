package org.flowengine.system.domain;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;

/** 外部回调与免登防重放记录：以租户、渠道、nonce 唯一约束阻断重放。 */
@Data
@TableName("sys_d9_replay_guard")
public class SysD9ReplayGuard implements Serializable {
    @Serial
    private static final long serialVersionUID = 1L;
    @TableId(value = "id", type = IdType.AUTO)
    private Long id;
    private String tenantId;
    private String nonce;
    private String channel;
    private LocalDateTime createdAt;
}

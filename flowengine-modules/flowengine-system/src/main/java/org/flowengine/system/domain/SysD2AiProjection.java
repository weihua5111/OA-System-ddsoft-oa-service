package org.flowengine.system.domain;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;

/** D2 真双轨 AI 侧投影：只存幂等键、业务对象引用与审计摘要，业务状态一律在既有领域服务。 */
@Data
@TableName("sys_d2_ai_projection")
public class SysD2AiProjection implements Serializable {
    @Serial
    private static final long serialVersionUID = 1L;
    @TableId(value = "id", type = IdType.AUTO)
    private Long id;
    private String tenantId;
    private Long actorId;
    private String action;
    private String bizRef;
    private String status;
    private String payloadJson;
    private String requestKey;
    private LocalDateTime createdAt;
}

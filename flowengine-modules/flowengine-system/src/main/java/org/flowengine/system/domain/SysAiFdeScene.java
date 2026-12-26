package org.flowengine.system.domain;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;

import lombok.Data;

/**
 * FDE 场景台账：场景归属域、绑定 Agent/资产、交付阶段与责任归属。
 * 20261226-chenweihua：场景必须挂到已登记的接入域；运行指标由用量契约派生，不落本表。
 */
@Data
@TableName("sys_ai_fde_scene")
public class SysAiFdeScene implements Serializable {
    @Serial private static final long serialVersionUID = 1L;
    @TableId(value = "scene_id", type = IdType.AUTO) private Long sceneId;
    private String tenantId;
    private String sceneCode;
    private String sceneName;
    private String description;
    private String domainCode;
    private String stage;
    private String agentCode;
    private String agentVersion;
    private String assetRefs;
    private String fdeOwner;
    private String bizOwner;
    private String pilotScope;
    private Boolean requiresApproval;
    private Integer targetCalls;
    private Integer targetSuccessRate;
    private LocalDateTime publishedAt;
    private String remark;
    private Long createdBy;
    private Long updatedBy;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}

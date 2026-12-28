package org.flowengine.infrastructure.studio.persistence;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import lombok.experimental.Accessors;
import org.flowengine.common.mybatis.handler.JsonbTypeHandler;

import java.time.LocalDateTime;

/**
 * Studio AI 生成 run 记录持久化对象（studio_ai_generation）。
 * 不声明 tenantId，由全局租户插件统一补列与过滤（与 StudioAiDraftPO 同约定）。
 * JSONB 列显式声明 JsonbTypeHandler（PG jsonb 不接受 varchar 参数）。
 * 20261227-chenweihua STUDIO-AI-08 WP2
 */
@Data
@Accessors(chain = true)
@TableName(value = "studio_ai_generation", autoResultMap = true)
public class StudioAiGenerationPO {

    @TableId(type = IdType.AUTO)
    private Long id;
    private String runId;
    private Long projectId;
    private Long pageId;
    private Long draftId;
    private String sessionId;
    private String workaiRunId;
    private String userId;
    private String intent;
    private String status;
    private String modelKey;
    private String referenceType;
    private String referenceRef;
    @TableField(value = "fidelity", typeHandler = JsonbTypeHandler.class)
    private String fidelityJson;
    private Integer promptTokens;
    private Integer completionTokens;
    private Integer latencyMs;
    private Integer repairCount;
    private String errorCode;
    @TableField(value = "request_summary", typeHandler = JsonbTypeHandler.class)
    private String requestSummaryJson;
    @TableField(value = "result_summary", typeHandler = JsonbTypeHandler.class)
    private String resultSummaryJson;
    private String createdBy;
    private LocalDateTime createTime;
    private LocalDateTime updateTime;
    private Integer delFlag;
}

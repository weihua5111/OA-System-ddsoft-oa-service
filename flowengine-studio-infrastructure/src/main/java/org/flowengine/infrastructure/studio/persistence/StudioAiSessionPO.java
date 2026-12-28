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
 * Studio AI 多轮编辑会话持久化对象（studio_ai_session）。
 * 不声明 tenantId，由全局租户插件统一补列与过滤（与 StudioAiGenerationPO / StudioAiDraftPO 同约定）。
 * JSONB 列显式声明 JsonbTypeHandler（PG jsonb 不接受 varchar 参数）。
 * 20261227-chenweihua STUDIO-AI-10
 */
@Data
@Accessors(chain = true)
@TableName(value = "studio_ai_session", autoResultMap = true)
public class StudioAiSessionPO {

    @TableId(type = IdType.AUTO)
    private Long id;
    private String sessionId;
    private Long projectId;
    private Long pageId;
    private String userId;
    private String title;
    @TableField(value = "selected_node_ids", typeHandler = JsonbTypeHandler.class)
    private String selectedNodeIdsJson;
    @TableField(value = "selection", typeHandler = JsonbTypeHandler.class)
    private String selectionJson;
    private Integer baseRevision;
    private Long lastDraftId;
    @TableField(value = "last_patch", typeHandler = JsonbTypeHandler.class)
    private String lastPatchJson;
    @TableField(value = "history", typeHandler = JsonbTypeHandler.class)
    private String historyJson;
    private Integer turnCount;
    private String status;
    private String lastErrorCode;
    private String createdBy;
    private LocalDateTime createTime;
    private LocalDateTime updateTime;
    private Integer delFlag;
}

package org.flowengine.studio.domain.model.entity;

import lombok.Data;
import lombok.experimental.Accessors;

import java.time.LocalDateTime;

/**
 * Studio AI 生成草稿（治理链持久化实体）。
 * <p>
 * 约束：模型生成结果只能落到本表，不允许直接写页面；人工确认后经受治理 Action
 * 由 {@code StudioPageApplicationService#patchOwned} 写页面并创建版本快照。
 */
@Data
@Accessors(chain = true)
public class StudioAiDraft {

    /** 主键ID */
    private Long id;
    /** 所属设计项目ID（NEW_PROJECT 草稿应用前为空） */
    private Long projectId;
    /** 目标页面ID（NEW_PAGE / NEW_PROJECT 草稿应用前为空） */
    private Long pageId;
    /** 应用目标类型：PAGE_PATCH（默认）/ NEW_PAGE / NEW_PROJECT */
    private String targetType;
    /** 任务类型：UI_GENERATION / COPYWRITING */
    private String taskType;
    /** UI 生成模式：PAGE / LAYOUT */
    private String uiMode;
    /** 使用的模型供应商标识 */
    private String providerId;
    /** 用户提示词 */
    private String prompt;
    /** 生成时页面 revision，应用时必须与页面当前 revision 一致 */
    private Integer baseRevision;
    /** 状态：DRAFT / APPLIED / REVERTED */
    private String status;
    /** 结构化生成结果 JSON */
    private String resultJson;
    /** 差异预览与待应用补丁 JSON */
    private String previewJson;
    /** 应用后的页面 revision */
    private Integer appliedRevision;
    /** 应用前快照版本ID（回退目标） */
    private Long rollbackVersionId;
    /** 应用后快照版本ID */
    private Long appliedVersionId;
    /** 乐观锁版本号 */
    private Integer version;
    /** 创建人ID */
    private String createdBy;
    /** 创建时间 */
    private LocalDateTime createTime;
    /** 更新时间 */
    private LocalDateTime updateTime;
}
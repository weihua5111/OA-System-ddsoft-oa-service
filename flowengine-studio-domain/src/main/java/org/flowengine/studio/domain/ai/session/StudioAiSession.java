package org.flowengine.studio.domain.ai.session;

import lombok.Data;
import lombok.experimental.Accessors;

import java.time.LocalDateTime;

/**
 * Studio AI 多轮元素级编辑会话（studio_ai_session 持久化实体）。
 * <p>
 * STUDIO-AI-10（Q9 结论：WorkAi fe_ai_* 表面向通用对话且 studio 模块不依赖 workai 模块，
 * 故 Studio 自建轻量会话表，仅存多轮上下文摘要）：
 * <ul>
 *   <li>会话绑定同一目标页面（pageId），跨页面复用同一 sessionId 拒绝（SESSION_INVALID）；</li>
 *   <li>只存选区/最近补丁/历史轮次摘要，不存密钥与页面完整内容；</li>
 *   <li>冲突/失败只更新 lastErrorCode，保留历史轮次与 lastDraftId。</li>
 * </ul>
 * 20261227-chenweihua STUDIO-AI-10
 */
@Data
@Accessors(chain = true)
public class StudioAiSession {

    /** 主键ID */
    private Long id;
    /** 会话ID（客户端提供或服务端生成；租户内唯一） */
    private String sessionId;
    /** 所属项目ID */
    private Long projectId;
    /** 绑定页面ID */
    private Long pageId;
    /** 会话所属用户ID（字符串） */
    private String userId;
    /** 会话标题（取自首轮指令摘要） */
    private String title;
    /** 最近一次选中节点 id 列表 JSON（jsonb 字符串数组） */
    private String selectedNodeIdsJson;
    /** 最近一次选区上下文 JSON（白名单字段） */
    private String selectionJson;
    /** 最近一次成功生成补丁草稿时的页面 revision */
    private Integer baseRevision;
    /** 最近一次成功生成的 studio_ai_draft.id */
    private Long lastDraftId;
    /** 最近一次补丁摘要 JSON（ops/变更 id 列表/added/updated/removed） */
    private String lastPatchJson;
    /** 多轮历史轮次 JSON（数组，最多保留最近 20 轮） */
    private String historyJson;
    /** 累计成功轮次计数（reset 后归零） */
    private Integer turnCount;
    /** 状态：ACTIVE */
    private String status;
    /** 最近一次失败错误码 */
    private String lastErrorCode;
    /** 创建人（用户ID 字符串） */
    private String createdBy;
    /** 创建时间 */
    private LocalDateTime createTime;
    /** 更新时间 */
    private LocalDateTime updateTime;
    /** 逻辑删除标志：0 存在 1 删除 */
    private Integer delFlag;
}

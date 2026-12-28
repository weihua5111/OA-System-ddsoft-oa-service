package org.flowengine.studio.domain.ai.generation;

import lombok.Data;
import lombok.experimental.Accessors;

import java.time.LocalDateTime;

/**
 * Studio AI 生成 run 记录（studio_ai_generation 持久化实体）。
 * <p>
 * 约束：
 * <ul>
 *   <li>只记录 run 级摘要（阶段/模型/token/耗时/修复次数/错误码），不保存明文密钥与敏感原文；</li>
 *   <li>一次生成/修复/多轮调用一条记录；run 开始即落库（RUNNING），结束更新为终态；</li>
 *   <li>取消/超时/上游异常只标 CANCELLED/FAILED + errorCode，不落草稿。</li>
 * </ul>
 * 20261227-chenweihua STUDIO-AI-08
 */
@Data
@Accessors(chain = true)
public class StudioAiGeneration {

    /** 主键ID */
    private Long id;
    /** 运行ID（UUID，SSE 协议 runId；租户内唯一） */
    private String runId;
    /** 所属项目ID（新建页面应用后回填） */
    private Long projectId;
    /** 目标页面ID（新建页面应用后回填） */
    private Long pageId;
    /** 关联 studio_ai_draft.id */
    private Long draftId;
    /** 复用 WorkAi conversation id（如有） */
    private String sessionId;
    /** 关联 WorkAi run/trace（如有） */
    private String workaiRunId;
    /** 发起用户ID */
    private String userId;
    /** 意图：CREATE_PROJECT / CREATE_PAGE / EDIT_PAGE / REPAIR / CLONE_IMAGE / CLONE_URL */
    private String intent;
    /** 状态：RUNNING / SUCCEEDED / FAILED / CANCELLED */
    private String status;
    /** 实际使用的模型标识（端点:模型） */
    private String modelKey;
    /** 参考类型：TEXT / IMAGE / URL（图/URL 复刻时） */
    private String referenceType;
    /** 受管资产 id 或 URL 摘要（脱敏） */
    private String referenceRef;
    /** 视觉保真指标 JSON（图/URL 复刻时，文本流为 null） */
    private String fidelityJson;
    /** 输入 token 数（累计） */
    private Integer promptTokens;
    /** 输出 token 数（累计） */
    private Integer completionTokens;
    /** 总耗时毫秒 */
    private Integer latencyMs;
    /** 自动修复轮数（0..maxRepairRounds） */
    private Integer repairCount;
    /** 失败/取消错误码 */
    private String errorCode;
    /** 请求摘要 JSON（不含密钥/敏感原文，只存 prompt 摘要与长度） */
    private String requestSummaryJson;
    /** 结果摘要 JSON（阶段耗时/校验/差异/草稿摘要） */
    private String resultSummaryJson;
    /** 创建人（用户ID 字符串） */
    private String createdBy;
    /** 创建时间 */
    private LocalDateTime createTime;
    /** 更新时间 */
    private LocalDateTime updateTime;
    /** 逻辑删除标志：0 存在 1 删除 */
    private Integer delFlag;
}

package org.flowengine.workflow.domain.model.opinion;

import lombok.Getter;
import lombok.Setter;

import java.time.LocalDateTime;

/**
 * 意见写入投影（AD-002 第十五批，意见写入链路端口化）。
 *
 * <p>承载 workflow-application 各任务操作服务（加签/减签/转交/转发/驳回/撤回/委托/
 * 临时会签/协同会签）写 fe_wf_opinion 时实际调用过的 setter 集，
 * 经 {@code OpinionRepository#insertSelective}（BaseMapper.insert 通道，null 列省略）
 * 或 {@code OpinionRepository#insertFullColumns}（insertOpinion 显式全列集通道）落库。
 *
 * <p><b>与 {@link Opinion} / {@link TimingSubmitOpinion} 的区别</b>：
 * <ul>
 *   <li>{@code Opinion} 是读侧全字段模型，配合 save 走 insertOpinion 且全字段转换；
 *       本模型只承载调用点实际赋值过的字段，未赋值字段保持 null——
 *       在 BaseMapper.insert 通道下「列不进 INSERT」的既有口径依赖于此；</li>
 *   <li>{@code TimingSubmitOpinion} 是六字段不可变 record，无法表达
 *       fillOpinionOperator 的两段式补列与协同会签分支的扩展列集。</li>
 * </ul>
 *
 * <p>两处与 {@code OpinionPO} 逐字一致的特殊 setter 语义（否则等价性即被破坏）：
 * <ul>
 *   <li>{@link #setOpinionId(String)}：null/空串 → 32 位无横线 UUID 兜底
 *       （列 NOT NULL + 唯一键，兜底格式与 PO 一致）；</li>
 *   <li>{@link #setOpinionTypeStr(String)}：只暂存字符串代码并记录「已被调用」，
 *       字符串→integer 的映射（null/未知代码→0）留在适配器侧经
 *       {@code OpinionPO#setOpinionTypeStr} 单点完成，杜绝两处映射表漂移。
 *       「是否被调用」必须建模：调用且传 null → opinion_type 落 0；未调用 →
 *       该列保持 null 不进 INSERT，两者在 BaseMapper.insert 通道下是不同列集。</li>
 * </ul>
 */
@Getter
public class OpinionWrite {

    /** 意见ID（null=调用点从未 setOpinionId，BaseMapper 通道该列省略） */
    private String opinionId;

    /** 实例ID */
    @Setter
    private String instId;

    /** 步骤ID */
    @Setter
    private String stepId;

    /** 用户ID（PO 侧 exist=false，不落列，仅内存语义保持） */
    @Setter
    private String userId;

    /** 意见内容 */
    @Setter
    private String content;

    /** 意见类型字符串代码（映射为 integer 的动作在适配器侧经 PO setter 完成） */
    private String opinionTypeCode;

    /** 调用点是否执行过 setOpinionTypeStr（true 时适配器才转码，null/未知→0） */
    private boolean opinionTypeStrInvoked;

    /** 创建时间 */
    @Setter
    private LocalDateTime createTime;

    /** 登录名（fe_wf_opinion 真实作者列） */
    @Setter
    private String loginName;

    /** 用户名 */
    @Setter
    private String userName;

    /** 部门 */
    @Setter
    private String department;

    /** 开始时间 */
    @Setter
    private LocalDateTime startTime;

    /** 发布时间 */
    @Setter
    private LocalDateTime postTime;

    /** 进度 */
    @Setter
    private String progress;

    /** 效率值 */
    @Setter
    private Integer efficiency;

    /** 强制提交状态 */
    @Setter
    private Integer forceStatus;

    /** 审批结果（integer 列，调用点直传数值，不走 Str 转换） */
    @Setter
    private Integer approvalResult;

    /** 删除标志 */
    @Setter
    private Integer delFlag;

    /** 审批人ID */
    @Setter
    private String approver;

    /** 审批人姓名 */
    @Setter
    private String approverName;

    /** 意见类型（另一含义的字符串列 type，与 opinionType 无关） */
    @Setter
    private String type;

    /**
     * 与 {@code OpinionPO#setOpinionId} 逐字一致的兜底：
     * null 或空串 → 32 位无横线 UUID。
     */
    public void setOpinionId(String opinionId) {
        this.opinionId = (opinionId == null || opinionId.isEmpty())
                ? java.util.UUID.randomUUID().toString().replace("-", "")
                : opinionId;
    }

    /**
     * 暂存类型字符串代码；integer 转换延迟到适配器（保持 PO 映射表单点权威）。
     * 与 {@code OpinionPO#setOpinionTypeStr} 同口径：传 null 表示「调用过但代码为 null」，
     * 落库列值为 0，而不是「未调用」。
     */
    public void setOpinionTypeStr(String typeCode) {
        this.opinionTypeCode = typeCode;
        this.opinionTypeStrInvoked = true;
    }
}

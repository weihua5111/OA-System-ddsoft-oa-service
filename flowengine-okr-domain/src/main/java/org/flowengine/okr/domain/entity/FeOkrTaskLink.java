package org.flowengine.okr.domain.entity;

import lombok.Data;
import lombok.experimental.Accessors;

import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.common.core.utils.StringUtils;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 任务关联（KR ↔ 任务多对多）。
 * 方案 §1.3 方案 C —— 自建关联表，任务域零侵入。
 *
 * <p><b>task_id 用 Long(bigint)</b> 对齐 collab_task.id。不用 collab_task_relation：
 * 其 external_no 是 varchar，承载不了雪花 bigint，且那是任务域所有的表，
 * 跨域写违反规范 §5.4。
 *
 * <p>明确不做：不在 OKR 侧注入 CollabTaskMapper。读写任务必须走 OkrTaskGateway 端口，
 * 因为任务域是草稿版会变，且仓库已有 3 套任务实现的前车之鉴。
 */
@Data
@Accessors(chain = true)
public class FeOkrTaskLink implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    private Long id;

    private Long keyResultId;

    /**
     * 任务支撑的计划；NULL 表示仅挂 KR（历史数据兼容）。
     * 开发时间：2026-11-10 作者：chenweihua ——「每个计划要有具体的支撑任务」，
     * 一个任务只属于一个计划，所以是单值列而不是再建一张关联表。
     */
    private Long planId;

    private Long objectiveId;

    private Long cycleId;

    /** 关联任务 id，bigint 对齐 collab_task.id */
    private Long taskId;

    /** support 支撑 / milestone 里程碑 */
    private String linkType;

    /** 1 里程碑型任务 */
    private String milestoneFlag;

    private Integer sortOrder;

    private String delFlag;

    private String tenantId;

    private Integer version;

    private Long createBy;
    private LocalDateTime createTime;
    private Long updateBy;
    private LocalDateTime updateTime;

    /**
     * 任务标题（<b>仅内存</b>，不落库）。
     * 用于日志与失败定位。刻意不映射到数据库列——
     * 任务标题归任务域所有，在 OKR 侧存一份副本会在任务改名后不一致，
     * 与「OKR 对任务只读」的边界冲突。需要时经 OkrTaskGateway 实时取。
     */
    private transient String taskTitleSnapshot;

    // ==================== 领域规则 ====================

    /** 身份完整性：必须指定 KR 与任务。挂载前置。 */
    public void requireIdentity() {
        if (keyResultId == null) {
            throw new ServiceException("任务关联必须指定关键结果");
        }
        if (taskId == null) {
            throw new ServiceException("任务关联必须指定任务");
        }
    }

    /**
     * 归属继承自 KR，不接受调用方传入——否则关联行会挂在别的 O/周期下，统计漏掉。
     */
    public void inheritFrom(FeOkrKeyResult kr) {
        this.objectiveId = kr.getObjectiveId();
        this.cycleId = kr.getCycleId();
    }

    /**
     * 挂载缺省：支撑型、非里程碑、未删除。只补空不覆盖显式值。
     * 手动挂载与拆解回挂共用此方法，保证两条路建出的关联行形状一致。
     */
    public void initForLink() {
        if (StringUtils.isBlank(linkType)) {
            this.linkType = "support";
        }
        if (StringUtils.isBlank(milestoneFlag)) {
            this.milestoneFlag = "0";
        }
        this.delFlag = "0";
    }
}

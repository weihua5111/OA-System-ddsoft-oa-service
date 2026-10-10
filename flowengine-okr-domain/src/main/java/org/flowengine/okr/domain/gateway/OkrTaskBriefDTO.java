package org.flowengine.okr.domain.gateway;

import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 任务简要信息（跨域只读投影）。
 * 20261010-chenweihua：OKR 侧对任务域的只读视图，字段按展示所需最小化。
 *
 * <p>为什么不直接返回任务的领域对象：那是任务域的模型，随其重构而变。
 * 只投影 OKR 真正要显示的 8 个字段，任务域改内部结构时这里不动。
 */
@Data
public class OkrTaskBriefDTO implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    private Long taskId;

    private String taskNo;

    private String title;

    /** 任务状态值，对齐 OaTaskStatus 9 态整数码 */
    private Integer status;

    /** 状态中文名，由网关侧解析，避免 OKR 侧重复维护状态字典 */
    private String statusLabel;

    private Integer priority;

    private Integer progress;

    private Long ownerId;

    private String ownerName;

    private LocalDateTime dueDate;

    private LocalDateTime completeTime;

    /**
     * 是否已完成。
     * 20261010-chenweihua：由网关按任务域 9 态判定后回填，OKR 侧不自己解释状态码——
     * 任务状态语义（9 态 vs 聚合根 4 态）是任务域的内部事务，OKR 侧解读必然出现口径分叉。
     */
    private Boolean finished;

    /**
     * 是否逾期。
     * 同样由网关判定，且已完成的任务不计逾期（完成时间晚于截止日才算真逾期，
     * 这个判断依赖任务域语义，必须在网关内完成）。
     */
    private Boolean overdue;
}

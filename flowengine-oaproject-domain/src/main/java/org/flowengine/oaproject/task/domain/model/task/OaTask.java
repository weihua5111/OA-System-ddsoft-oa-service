package org.flowengine.oaproject.task.domain.model.task;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.Data;
import lombok.NoArgsConstructor;
import org.flowengine.domain.AggregateRoot;
import org.flowengine.domain.event.DomainEvent;

import java.time.LocalDateTime;

/**
 * OA任务聚合根
 *
 * @author 陈伟华
 * @since JDK 25
 */
@Data
@NoArgsConstructor
public class OaTask extends AggregateRoot<OaTask> {

    private Long id;

    /** 任务标题 */
    @NotBlank(message = "任务标题不能为空")
    private String taskTitle;

    /** 任务描述 */
    private String taskDescription;

    /** 所属项目ID */
    private Long projectId;

    /** 任务状态：1-待办 2-进行中 3-已完成 4-已取消 */
    @NotNull(message = "任务状态不能为空")
    private Integer status;

    /** 优先级：1-低 2-中 3-高 4-紧急 */
    @NotNull(message = "优先级不能为空")
    private Integer priority;

    /** 负责任人用户ID */
    private Long assigneeUserId;

    /** 截止日期 */
    private LocalDateTime dueDate;

    /** 完成时间 */
    private LocalDateTime completeTime;

    /** 预计工时（小时） */
    private Integer estimatedHours;

    /** 实际工时（小时） */
    private Integer actualHours;

    /** 父任务ID（用于子任务） */
    private Long parentTaskId;

    /** 所属模块/分类ID */
    private Long moduleId;

    /** 排序号 */
    private Integer sortOrder;

    // ========== 聚合根业务方法 ==========

    /**
     * 派发任务
     */
    public void assignTo(Long userId) {
        this.assigneeUserId = userId;
    }

    /**
     * 开始任务（待办 → 进行中）
     */
    public void start() {
        if (this.status != null && this.status == 1) {
            this.status = 2;
        }
    }

    /**
     * 完成任务（进行中 → 已完成）
     */
    public void complete() {
        if (this.status != null && this.status == 2) {
            this.status = 3;
            this.completeTime = LocalDateTime.now();
        }
    }

    /**
     * 取消任务（待办/进行中 → 已取消）
     */
    public void cancel() {
        if (this.status != null && (this.status == 1 || this.status == 2)) {
            this.status = 4;
        }
    }

    /**
     * 重新打开（已完成/已取消 → 待办）
     */
    public void reopen() {
        if (this.status != null && (this.status == 3 || this.status == 4)) {
            this.status = 1;
            this.completeTime = null;
        }
    }

    /**
     * 业务不变验证：紧急任务必须设置截止日期
     */
    public void setPriority(Integer priority) {
        this.priority = priority;
        if (priority != null && priority == 4 && this.dueDate == null) {
            this.dueDate = LocalDateTime.now().plusDays(3);
        }
    }

    /**
     * 判断是否逾期
     */
    public boolean isOverdue() {
        return this.dueDate != null
            && this.dueDate.isBefore(LocalDateTime.now())
            && this.status != 3
            && this.status != 4;
    }

    // ========== AggregateRoot 抽象方法实现 ==========

    @Override
    protected Class<OaTask> getType() {
        return OaTask.class;
    }

    @Override
    public void applyEvent(DomainEvent event) {
        // TODO: 根据事件类型应用状态变更
    }
}

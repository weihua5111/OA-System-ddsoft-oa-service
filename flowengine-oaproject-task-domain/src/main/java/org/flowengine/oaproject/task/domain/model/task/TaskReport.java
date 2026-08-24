package org.flowengine.oaproject.task.domain.model.task;

import lombok.Data;
import lombok.NoArgsConstructor;
import org.flowengine.domain.AggregateRoot;
import org.flowengine.domain.event.DomainEvent;

import java.time.LocalDateTime;

/**
 * 任务报表（聚合根）
 *
 * @author 陈伟华
 * @since JDK 25
 */
@Data
@NoArgsConstructor
public class TaskReport extends AggregateRoot<TaskReport> {

    private Long id;

    /** 报表用户ID */
    private Long reportUserId;

    /** 任务ID */
    private Long taskId;

    /** 报表内容 */
    private String content;

    /** 工作时长（小时） */
    private Integer workHours;

    /** 报表日期 */
    private LocalDateTime reportDate;

    /** 创建时间（继承自 AggregateRoot） */

    @Override
    protected Class<TaskReport> getType() {
        return TaskReport.class;
    }

    @Override
    public void applyEvent(DomainEvent event) {
        // TODO: 根据事件类型应用状态变更
    }
}

package org.flowengine.oaproject.task.domain.model.task;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;
import org.flowengine.domain.Entity;

import java.time.LocalDateTime;

/**
 * 任务检查项（子实体）
 *
 * @author 陈伟华
 * @since JDK 25
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class TaskCheckItem extends Entity<TaskCheckItem> {

    private Long id;

    /** 所属任务ID */
    private Long taskId;

    /** 检查项标题 */
    private String itemTitle;

    /** 是否已完成 */
    private Boolean checked;

    /** 排序号 */
    private Integer sortOrder;

    private Long createBy;
    private LocalDateTime createTime;

    /**
     * 标记为已完成
     */
    public void check() {
        this.checked = true;
    }

    /**
     * 标记为未完成
     */
    public void uncheck() {
        this.checked = false;
    }

    @Override
    protected Class<TaskCheckItem> getType() {
        return TaskCheckItem.class;
    }
}

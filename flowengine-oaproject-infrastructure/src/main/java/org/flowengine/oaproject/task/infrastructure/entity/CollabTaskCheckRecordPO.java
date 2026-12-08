package org.flowengine.oaproject.task.infrastructure.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.io.Serializable;
import java.time.LocalDate;
import java.time.LocalDateTime;
import org.flowengine.oaproject.task.domain.model.CollabTaskCheckRecord;

/**
 * 检查事项的定时检查记录（collab_task_check_record）
 *
 * <p>：一条检查事项（collab_task_checklist）按周期产生多条检查记录，
 * 历史记录只追加不覆盖，便于追溯每次检查的结论；taskId 冗余落库是为了任务维度
 * 直接聚合「到期未检查 / 已检查次数」，避免 checklist 与 record 两表联查。
 *
 */
@Data
@TableName("collab_task_check_record")
public class CollabTaskCheckRecordPO implements CollabTaskCheckRecord, Serializable {

    private static final long serialVersionUID = 1L;

    @TableId(value = "id", type = IdType.AUTO)
    private Long id;

    /** 所属检查事项 id */
    private Long checkItemId;

    /** 冗余的任务 id（= 检查事项的 taskId） */
    private Long taskId;

    /** 冗余的子任务 id，便于子任务维度统计 */
    private Long subTaskId;

    /** 本次检查日期 */
    private LocalDate checkDate;

    /** 检查结果说明 */
    private String result;

    /** 本次检查是否通过 0否 1是 */
    private Integer finished;

    private Long checkBy;

    /** 检查人姓名（反范式，列表免联表） */
    private String checkByName;

    private LocalDateTime createTime;

    @TableLogic
    private Integer delFlag;
}

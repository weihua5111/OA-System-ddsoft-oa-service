package org.flowengine.system.domain;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * IM AI 待办落库实体（im_ai_todo）。
 * 20261227-chenweihua：仅保存由待办候选经人工确认后落库的数据，可继续转日程（calendar_event_id 绑定）。
 */
@Data
@TableName("im_ai_todo")
public class ImAiTodo implements Serializable {
    @Serial
    private static final long serialVersionUID = 1L;

    @TableId(value = "id", type = IdType.AUTO)
    private Long id;
    private String tenantId;
    private Long userId;
    private String sessionId;
    private String sessionType;
    private String sessionName;
    private String content;
    /** PENDING 待处理 / SCHEDULED 已转日程 / DONE 已完成 */
    private String status;
    /** 转日程后绑定的日程事件 ID（OaCalendarAppService 返回字符串 ID） */
    private String calendarEventId;
    private LocalDateTime scheduleStartTime;
    private LocalDateTime scheduleEndTime;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}

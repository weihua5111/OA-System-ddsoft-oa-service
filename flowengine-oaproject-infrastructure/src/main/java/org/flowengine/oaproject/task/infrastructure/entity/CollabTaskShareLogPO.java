package org.flowengine.oaproject.task.infrastructure.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.io.Serializable;
import java.time.LocalDateTime;
import org.flowengine.oaproject.task.domain.model.CollabTaskShareLog;

/**
 * 分享访问日志持久化实体（collab_task_share_log，B-P3-01，审计级不可删）
 *
 */
@Data
@TableName("collab_task_share_log")
public class CollabTaskShareLogPO implements CollabTaskShareLog, Serializable {

    private static final long serialVersionUID = 1L;

    @TableId(value = "id", type = IdType.AUTO)
    private Long id;

    /** 关联分享ID */
    private Long shareId;

    /** 外部访客姓名 */
    private String visitorName;

    /** 访客IP */
    private String visitorIp;

    /** 访客UA */
    private String visitorUa;

    /** 行为 view/download/upload */
    private String action;

    /** 访问时间 */
    private LocalDateTime accessTime;
}
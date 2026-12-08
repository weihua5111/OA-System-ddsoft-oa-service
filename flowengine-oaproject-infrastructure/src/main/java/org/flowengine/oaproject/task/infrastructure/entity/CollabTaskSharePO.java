package org.flowengine.oaproject.task.infrastructure.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.io.Serializable;
import java.time.LocalDateTime;
import org.flowengine.oaproject.task.domain.model.CollabTaskShare;

/**
 * 分享链接持久化实体（collab_task_share，B-P3-01）
 *
 */
@Data
@TableName("collab_task_share")
public class CollabTaskSharePO implements CollabTaskShare, Serializable {

    private static final long serialVersionUID = 1L;

    @TableId(value = "id", type = IdType.AUTO)
    private Long id;

    /** 关联任务ID */
    private Long taskId;

    /** 分享令牌（URL 鉴权） */
    private String token;

    /** 创建人 */
    private Long creatorId;

    /** 权限 view/comment/upload/progress */
    private String permission;

    /** 访问密码（空=免密） */
    private String password;

    /** 过期时间（空=永久） */
    private LocalDateTime expireTime;

    /** 访问水印 1开/0关 */
    private Integer watermark;

    /** 状态 1有效/0已撤销 */
    private Integer status;

    /** 访问次数 */
    private Integer viewCount;

    private Long createBy;

    private LocalDateTime createTime;

    @TableLogic
    private Integer delFlag;
}
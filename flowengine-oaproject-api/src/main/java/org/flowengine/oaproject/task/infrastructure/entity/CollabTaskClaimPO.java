package org.flowengine.oaproject.task.infrastructure.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 抢单池持久化实体（collab_task_claim，B-P3-03）
 *
 * @author 陈伟华
 * @since JDK 25
 */
@Data
@TableName("collab_task_claim")
public class CollabTaskClaimPO implements Serializable {

    private static final long serialVersionUID = 1L;

    @TableId(value = "id", type = IdType.AUTO)
    private Long id;

    /** 关联任务ID */
    private Long taskId;

    /** 认领人 */
    private Long claimerId;

    /** 认领人姓名 */
    private String claimerName;

    /** 状态 1可认领/0已领取 */
    private Integer status;

    /** 认领时间 */
    private LocalDateTime claimTime;

    private Long createBy;

    private LocalDateTime createTime;

    @TableLogic
    private Integer delFlag;
}
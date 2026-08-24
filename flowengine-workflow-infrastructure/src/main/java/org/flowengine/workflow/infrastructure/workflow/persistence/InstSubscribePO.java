package org.flowengine.workflow.infrastructure.workflow.persistence;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import java.time.LocalDateTime;

/**
 * 流程实例订阅持久化对象 - 对应 fe_wf_inst_subscribe 表
 * 用于保存用户对流程实例动态通知的订阅记录
 */
@Data
@TableName("fe_wf_inst_subscribe")
public class InstSubscribePO {

    @TableId(type = IdType.ASSIGN_ID)
    private Long id;

    /** 实例ID */
    private String instId;

    /** 用户ID */
    private String userId;

    /** 订阅类型: all-全部动态, comment-仅评论, status-状态变更 */
    private String subscribeType;

    /** 订阅时间 */
    private LocalDateTime subscribeTime;

    /** 过期时间 */
    private LocalDateTime expireTime;

    /** 创建时间 */
    private LocalDateTime createTime;

    /** 更新时间 */
    private LocalDateTime updateTime;

    /** 删除标志: 0-正常, 1-已删除 */
    private Integer delFlag;
}

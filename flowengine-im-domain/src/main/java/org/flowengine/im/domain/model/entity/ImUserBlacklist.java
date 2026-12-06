package org.flowengine.im.domain.model.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * IM 用户黑名单实体（单向拉黑关系）。
 * <p>同一发起人对同一被拉黑人只保留一条记录（表上有唯一约束）。
 * 20261206-chenweihua
 */
@Data
@TableName("im_user_blacklist")
public class ImUserBlacklist {

    /** 主键ID */
    @TableId(type = IdType.ASSIGN_UUID)
    private String id;

    /** 拉黑发起人用户ID（字符串口径，与 IM 消息里的用户ID一致） */
    private String userId;

    /** 被拉黑用户ID */
    private String blockedUserId;

    /** 拉黑时间 */
    private LocalDateTime createTime;

    /** 租户编号 */
    private String tenantId;
}

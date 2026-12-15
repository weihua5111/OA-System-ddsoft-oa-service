package org.flowengine.im.infrastructure.persistence.po;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * IM 用户黑名单持久化对象（M4 im I1 批：字段与注解逐字承接纯化前 {@code ImUserBlacklist} 实体）。
 */
@Data
@TableName("im_user_blacklist")
public class ImUserBlacklistPO {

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

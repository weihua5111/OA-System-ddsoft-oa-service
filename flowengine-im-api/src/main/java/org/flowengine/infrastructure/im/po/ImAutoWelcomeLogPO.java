package org.flowengine.infrastructure.im.po;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * ImAutoWelcomeLogPO - Auto Welcome Message Send Log Persistence Object
 *
 * @author 陈伟华
 */
@Data
@TableName("im_auto_welcome_user_log")
public class ImAutoWelcomeLogPO {

    @TableId(type = IdType.AUTO)
    private Long logId;

    private String welcomeId;

    private Long userId;

    private Long toUserId;

    private String groupId;

    private String sessionId;

    private String welcomeContent;

    private LocalDateTime sendTime;

    private Boolean isRead;

    private LocalDateTime readTime;

    private LocalDateTime createTime;
}

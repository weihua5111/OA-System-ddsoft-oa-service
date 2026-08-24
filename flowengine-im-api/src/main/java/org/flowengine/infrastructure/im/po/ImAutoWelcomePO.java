package org.flowengine.infrastructure.im.po;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * ImAutoWelcomePO - Auto Welcome Message Persistence Object
 *
 * @author 陈伟华
 */
@Data
@TableName("im_auto_welcome")
public class ImAutoWelcomePO {

    @TableId(type = IdType.INPUT)
    private String welcomeId;

    private String welcomeName;

    private String welcomeType;

    private String triggerType;

    private String welcomeContent;

    private String welcomePicture;

    private String welcomeAudio;

    private Boolean isEnabled;

    private Integer priority;

    /** Owner User ID */
    private Long userId;

    /** Is Open (for welcome type control) */
    private Integer isOpen;

    /** Welcome Word (display text for welcome message) */
    private String welcomeWord;

    private String createBy;

    private LocalDateTime createTime;

    private String updateBy;

    private LocalDateTime updateTime;

    private Integer delFlag;

    private String remark;
}

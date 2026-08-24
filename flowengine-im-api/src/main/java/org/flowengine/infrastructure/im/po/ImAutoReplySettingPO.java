package org.flowengine.infrastructure.im.po;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.io.Serializable;
import java.time.LocalDateTime;

@Data
@TableName("fe_im_auto_reply_setting")
public class ImAutoReplySettingPO implements Serializable {

    private static final long serialVersionUID = 1L;

    @TableId(type = IdType.ASSIGN_ID)
    private Long id;

    private Long userId;

    private String keyword;

    private String replyContent;

    private Integer matchMode;

    private Boolean enabled;

    private Integer isOpen;

    private Integer priority;

    private String replyType;

    private String autoReplySwitch;

    private String createBy;

    private LocalDateTime createTime;

    private String updateBy;

    private LocalDateTime updateTime;

    private String delFlag;

    private String tenantId;

    public Boolean getIsEnabled() {
        return enabled;
    }

    public void setIsEnabled(Boolean enabled) {
        this.enabled = enabled;
    }

    public Integer getIsOpen() {
        return isOpen;
    }

    public void setIsOpen(Integer isOpen) {
        this.isOpen = isOpen;
    }
}

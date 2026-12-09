package org.flowengine.infrastructure.im.po;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 对齐 im_auto_reply_setting 实表（原 fe_im_auto_reply_setting 不存在）
 */
@Data
@TableName("im_auto_reply_setting")
public class ImAutoReplySettingPO implements Serializable {

    private static final long serialVersionUID = 1L;

    @TableId(type = IdType.INPUT)
    private Long id;

    private String replyType;
    private String keyword;
    private String keywordLogic;
    private String replyContent;
    private String replyType2;
    private String replyContent2;
    private String replyType3;
    private String replyContent3;
    private Integer priority;
    private Integer isOpen;
    private String matchMode;
    private String beginTime;
    private String endTime;
    private String createBy;
    private LocalDateTime createTime;
    private String updateBy;
    private LocalDateTime updateTime;
    private Integer delFlag;
}

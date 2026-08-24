package org.flowengine.im.infrastructure.persistence.po;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import java.time.LocalDateTime;

@Data
@TableName("im_assistant_setting")
public class ImAssistantSettingPO {
    @TableId(type = IdType.ASSIGN_UUID)
    private String imAssistantSettingId;
    private String name;
    private Integer backgroundImageType;
    private String backgroundImage;
    private String backgroundColour;
    private String leftBubbleColour;
    private String leftBubbleCharacters;
    private String rightBubbleColour;
    private String rightBubbleCharacters;
    private String logoImageAddress;
    private String robotImageAddress;
    private String receptionList;
    private String help;
    private String selectedApp;
    private String selectedAppName;
    private String originMarking;
    private String isOpenColumn;
    private String columnId;
    private String columnName;
    private String isHistory;
    private String isNoLogin;
    private String virtuallyUserId;
    private String photo;
    private String createBy;
    private LocalDateTime createTime;
    private String updateBy;
    private LocalDateTime updateTime;
    private Integer delFlag;
}

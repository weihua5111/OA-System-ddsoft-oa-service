package org.flowengine.im.infrastructure.persistence.po;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import java.time.LocalDateTime;

@Data
@TableName("im_assistant_setting")
public class ImAssistantSettingPO {
    @TableId
    private Long id;
    private String virtuallyUserId;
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
    private Integer isOpenColumn;
    private String columnId;
    private String columnName;
    private Integer isHistory;
    private Integer isNoLogin;
    private Integer isOpen;
    private Integer delFlag;
    private String photo;
    private String createBy;
    private String updateBy;
    private LocalDateTime createTime;
    private LocalDateTime updateTime;
}

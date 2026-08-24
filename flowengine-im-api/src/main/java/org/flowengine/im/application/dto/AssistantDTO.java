package org.flowengine.im.application.dto;

import lombok.Data;
import java.time.LocalDateTime;

/**
 * 小助理DTO
 * 支持27个字段的完整构造函数
 *
 * @author 陈伟华
 * @note 20260416-修复编译错误：扩展字段以支持 ImAssistantApplicationService
 */
@Data
public class AssistantDTO {
    private String id;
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
    private String virtuallyUserId;
    private String photo;
    private String createBy;
    private LocalDateTime createTime;
    private Integer delFlag;

    public AssistantDTO() {
    }

    public AssistantDTO(String id, String name, Integer backgroundImageType, String backgroundImage,
                         String backgroundColour, String leftBubbleColour, String leftBubbleCharacters,
                         String rightBubbleColour, String rightBubbleCharacters, String logoImageAddress,
                         String robotImageAddress, String receptionList, String help,
                         String selectedApp, String selectedAppName, String originMarking,
                         Integer isOpenColumn, String columnId, String columnName,
                         Integer isHistory, Integer isNoLogin, String virtuallyUserId,
                         String photo, String createBy, LocalDateTime createTime, Integer delFlag) {
        this.id = id;
        this.name = name;
        this.backgroundImageType = backgroundImageType;
        this.backgroundImage = backgroundImage;
        this.backgroundColour = backgroundColour;
        this.leftBubbleColour = leftBubbleColour;
        this.leftBubbleCharacters = leftBubbleCharacters;
        this.rightBubbleColour = rightBubbleColour;
        this.rightBubbleCharacters = rightBubbleCharacters;
        this.logoImageAddress = logoImageAddress;
        this.robotImageAddress = robotImageAddress;
        this.receptionList = receptionList;
        this.help = help;
        this.selectedApp = selectedApp;
        this.selectedAppName = selectedAppName;
        this.originMarking = originMarking;
        this.isOpenColumn = isOpenColumn;
        this.columnId = columnId;
        this.columnName = columnName;
        this.isHistory = isHistory;
        this.isNoLogin = isNoLogin;
        this.virtuallyUserId = virtuallyUserId;
        this.photo = photo;
        this.createBy = createBy;
        this.createTime = createTime;
        this.delFlag = delFlag;
    }
}

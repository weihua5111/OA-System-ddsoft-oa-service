package org.flowengine.im.domain.model.aggregate;

import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * ImAssistantSetting - AI Assistant Configuration Aggregate Root
 *
 * @author 陈伟华
 */
public class ImAssistantSetting implements Serializable {

    private static final long serialVersionUID = 1L;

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
    private String isHistory;
    private String isNoLogin;
    private String virtuallyUserId;
    private String photo;
    private String createBy;
    private LocalDateTime createTime;
    private String updateBy;
    private LocalDateTime updateTime;
    private Integer delFlag;

    public ImAssistantSetting() {
    }

    public ImAssistantSetting(String imAssistantSettingId, String name, Integer backgroundImageType,
            String backgroundImage, String backgroundColour, String leftBubbleColour,
            String leftBubbleCharacters, String rightBubbleColour, String rightBubbleCharacters,
            String logoImageAddress, String robotImageAddress, String receptionList,
            String help, String selectedApp, String selectedAppName, String originMarking,
            String isOpenColumn, String columnId, String isHistory, String isNoLogin,
            String virtuallyUserId, String photo, String createBy, LocalDateTime createTime,
            String updateBy, LocalDateTime updateTime, Integer delFlag) {
        this.imAssistantSettingId = imAssistantSettingId;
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
        this.isHistory = isHistory;
        this.isNoLogin = isNoLogin;
        this.virtuallyUserId = virtuallyUserId;
        this.photo = photo;
        this.createBy = createBy;
        this.createTime = createTime;
        this.updateBy = updateBy;
        this.updateTime = updateTime;
        this.delFlag = delFlag;
    }

    public String getImAssistantSettingId() {
        return imAssistantSettingId;
    }

    public void setImAssistantSettingId(String imAssistantSettingId) {
        this.imAssistantSettingId = imAssistantSettingId;
    }

    public String getName() {
        return name;
    }

    public void setName(String name) {
        this.name = name;
    }

    public Integer getBackgroundImageType() {
        return backgroundImageType;
    }

    public void setBackgroundImageType(Integer backgroundImageType) {
        this.backgroundImageType = backgroundImageType;
    }

    public String getBackgroundImage() {
        return backgroundImage;
    }

    public void setBackgroundImage(String backgroundImage) {
        this.backgroundImage = backgroundImage;
    }

    public String getBackgroundColour() {
        return backgroundColour;
    }

    public void setBackgroundColour(String backgroundColour) {
        this.backgroundColour = backgroundColour;
    }

    public String getLeftBubbleColour() {
        return leftBubbleColour;
    }

    public void setLeftBubbleColour(String leftBubbleColour) {
        this.leftBubbleColour = leftBubbleColour;
    }

    public String getLeftBubbleCharacters() {
        return leftBubbleCharacters;
    }

    public void setLeftBubbleCharacters(String leftBubbleCharacters) {
        this.leftBubbleCharacters = leftBubbleCharacters;
    }

    public String getRightBubbleColour() {
        return rightBubbleColour;
    }

    public void setRightBubbleColour(String rightBubbleColour) {
        this.rightBubbleColour = rightBubbleColour;
    }

    public String getRightBubbleCharacters() {
        return rightBubbleCharacters;
    }

    public void setRightBubbleCharacters(String rightBubbleCharacters) {
        this.rightBubbleCharacters = rightBubbleCharacters;
    }

    public String getLogoImageAddress() {
        return logoImageAddress;
    }

    public void setLogoImageAddress(String logoImageAddress) {
        this.logoImageAddress = logoImageAddress;
    }

    public String getRobotImageAddress() {
        return robotImageAddress;
    }

    public void setRobotImageAddress(String robotImageAddress) {
        this.robotImageAddress = robotImageAddress;
    }

    public String getReceptionList() {
        return receptionList;
    }

    public void setReceptionList(String receptionList) {
        this.receptionList = receptionList;
    }

    public String getHelp() {
        return help;
    }

    public void setHelp(String help) {
        this.help = help;
    }

    public String getSelectedApp() {
        return selectedApp;
    }

    public void setSelectedApp(String selectedApp) {
        this.selectedApp = selectedApp;
    }

    public String getSelectedAppName() {
        return selectedAppName;
    }

    public void setSelectedAppName(String selectedAppName) {
        this.selectedAppName = selectedAppName;
    }

    public String getOriginMarking() {
        return originMarking;
    }

    public void setOriginMarking(String originMarking) {
        this.originMarking = originMarking;
    }

    public String getIsOpenColumn() {
        return isOpenColumn;
    }

    public void setIsOpenColumn(String isOpenColumn) {
        this.isOpenColumn = isOpenColumn;
    }

    public String getColumnId() {
        return columnId;
    }

    public void setColumnId(String columnId) {
        this.columnId = columnId;
    }

    public String getIsHistory() {
        return isHistory;
    }

    public void setIsHistory(String isHistory) {
        this.isHistory = isHistory;
    }

    public String getIsNoLogin() {
        return isNoLogin;
    }

    public void setIsNoLogin(String isNoLogin) {
        this.isNoLogin = isNoLogin;
    }

    public String getVirtuallyUserId() {
        return virtuallyUserId;
    }

    public void setVirtuallyUserId(String virtuallyUserId) {
        this.virtuallyUserId = virtuallyUserId;
    }

    public String getPhoto() {
        return photo;
    }

    public void setPhoto(String photo) {
        this.photo = photo;
    }

    public String getCreateBy() {
        return createBy;
    }

    public void setCreateBy(String createBy) {
        this.createBy = createBy;
    }

    public LocalDateTime getCreateTime() {
        return createTime;
    }

    public void setCreateTime(LocalDateTime createTime) {
        this.createTime = createTime;
    }

    public String getUpdateBy() {
        return updateBy;
    }

    public void setUpdateBy(String updateBy) {
        this.updateBy = updateBy;
    }

    public LocalDateTime getUpdateTime() {
        return updateTime;
    }

    public void setUpdateTime(LocalDateTime updateTime) {
        this.updateTime = updateTime;
    }

    public Integer getDelFlag() {
        return delFlag;
    }

    public void setDelFlag(Integer delFlag) {
        this.delFlag = delFlag;
    }
}

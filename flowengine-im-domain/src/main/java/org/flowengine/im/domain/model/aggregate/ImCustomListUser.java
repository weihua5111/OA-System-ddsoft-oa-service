package org.flowengine.im.domain.model.aggregate;

import java.time.LocalDateTime;
import java.util.Objects;

/**
 * ImCustomListUser - Custom List User Member Aggregate Root
 * <p>
 * Represents a user's membership in a custom list.
 *
 * @author 陈伟华
 */
public class ImCustomListUser {

    private Long id;
    private String customListId;
    private Long userId;
    private String userName;
    private String userAvatar;
    private String nickName;
    private String remark;
    private Integer memberOrder;
    private LocalDateTime addTime;
    private String createBy;
    private String delFlag;

    public ImCustomListUser() {
    }

    public ImCustomListUser(String customListId, Long userId, String userName, String userAvatar) {
        this.customListId = customListId;
        this.userId = userId;
        this.userName = userName;
        this.userAvatar = userAvatar;
        this.addTime = LocalDateTime.now();
        this.memberOrder = 0;
        this.delFlag = "0";
    }

    public static ImCustomListUser create(String customListId, Long userId, String userName, String userAvatar) {
        return new ImCustomListUser(customListId, userId, userName, userAvatar);
    }

    public void updateNickName(String nickName) {
        this.nickName = nickName;
    }

    public void updateRemark(String remark) {
        this.remark = remark;
    }

    public void updateMemberOrder(Integer order) {
        this.memberOrder = order;
    }

    public void markAsDeleted() {
        this.delFlag = "1";
    }

    public boolean isDeleted() {
        return "1".equals(this.delFlag);
    }

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public String getCustomListId() {
        return customListId;
    }

    public void setCustomListId(String customListId) {
        this.customListId = customListId;
    }

    public Long getUserId() {
        return userId;
    }

    public void setUserId(Long userId) {
        this.userId = userId;
    }

    public String getUserName() {
        return userName;
    }

    public void setUserName(String userName) {
        this.userName = userName;
    }

    public String getUserAvatar() {
        return userAvatar;
    }

    public void setUserAvatar(String userAvatar) {
        this.userAvatar = userAvatar;
    }

    public String getNickName() {
        return nickName;
    }

    public void setNickName(String nickName) {
        this.nickName = nickName;
    }

    public String getRemark() {
        return remark;
    }

    public void setRemark(String remark) {
        this.remark = remark;
    }

    public Integer getMemberOrder() {
        return memberOrder;
    }

    public void setMemberOrder(Integer memberOrder) {
        this.memberOrder = memberOrder;
    }

    public LocalDateTime getAddTime() {
        return addTime;
    }

    public void setAddTime(LocalDateTime addTime) {
        this.addTime = addTime;
    }

    public String getCreateBy() {
        return createBy;
    }

    public void setCreateBy(String createBy) {
        this.createBy = createBy;
    }

    public String getDelFlag() {
        return delFlag;
    }

    public void setDelFlag(String delFlag) {
        this.delFlag = delFlag;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (o == null || getClass() != o.getClass()) return false;
        ImCustomListUser that = (ImCustomListUser) o;
        return Objects.equals(id, that.id) &&
               Objects.equals(customListId, that.customListId) &&
               Objects.equals(userId, that.userId);
    }

    @Override
    public int hashCode() {
        return Objects.hash(id, customListId, userId);
    }
}

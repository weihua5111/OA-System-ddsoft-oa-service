package org.flowengine.im.domain.model.aggregate;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.security.SecureRandom;

/**
 * ImCustomList - Custom List Aggregate Root
 * <p>
 * Represents a user's custom contact list.
 *
 * @author 陈伟华
 */
public class ImCustomList {

    /** 20261018-chenweihua-安全整改（L-7）：ID/物理文件名后缀改用密码学安全随机源。 */
    /** Math.random() 是线性同余发生器，观测若干次输出即可推算后续值，文件名与业务 ID 可被预测。 */
    private static final SecureRandom ID_RANDOM = new SecureRandom();

    private String customListId;
    private Long userId;
    private String listName;
    private String listIcon;
    private String listColor;
    private Integer listOrder;
    private Boolean isPublic;
    private Boolean allowSearch;
    private Integer maxMembers;
    private Integer memberCount;
    private LocalDateTime createTime;
    private LocalDateTime updateTime;
    private String createBy;
    private String updateBy;
    private String delFlag;
    private String remark;

    private final List<ImCustomListUser> members = new ArrayList<>();

    public ImCustomList() {
        this.listOrder = 0;
        this.isPublic = false;
        this.allowSearch = false;
        this.maxMembers = 100;
        this.memberCount = 0;
        this.delFlag = "0";
    }

    public static ImCustomList create(Long userId, String listName, String listIcon, String listColor) {
        ImCustomList list = new ImCustomList();
        list.customListId = generateId();
        list.userId = userId;
        list.listName = listName;
        list.listIcon = listIcon;
        list.listColor = listColor;
        list.createTime = LocalDateTime.now();
        return list;
    }

    private static String generateId() {
        return "cl-" + System.currentTimeMillis() + "-" + ID_RANDOM.nextInt(10000);
    }

    public void updateName(String listName) {
        this.listName = listName;
        this.updateTime = LocalDateTime.now();
    }

    public void updateIcon(String listIcon) {
        this.listIcon = listIcon;
        this.updateTime = LocalDateTime.now();
    }

    public void updateColor(String listColor) {
        this.listColor = listColor;
        this.updateTime = LocalDateTime.now();
    }

    public void updateOrder(Integer order) {
        this.listOrder = order;
        this.updateTime = LocalDateTime.now();
    }

    public void updateVisibility(Boolean isPublic, Boolean allowSearch) {
        this.isPublic = isPublic;
        this.allowSearch = allowSearch;
        this.updateTime = LocalDateTime.now();
    }

    public void updateMaxMembers(Integer maxMembers) {
        this.maxMembers = maxMembers;
        this.updateTime = LocalDateTime.now();
    }

    public void incrementMemberCount() {
        this.memberCount++;
    }

    public void decrementMemberCount() {
        if (this.memberCount > 0) {
            this.memberCount--;
        }
    }

    public void markAsDeleted() {
        this.delFlag = "1";
    }

    public boolean isDeleted() {
        return "1".equals(this.delFlag);
    }

    public boolean canAddMember() {
        return this.memberCount < this.maxMembers;
    }

    public void addMember(ImCustomListUser member) {
        if (!canAddMember()) {
            throw new IllegalStateException("List has reached maximum members");
        }
        if (member != null && !hasMember(member.getUserId())) {
            this.members.add(member);
            incrementMemberCount();
        }
    }

    public void removeMember(Long userId) {
        this.members.removeIf(m -> userId.equals(m.getUserId()));
        decrementMemberCount();
    }

    public boolean hasMember(Long userId) {
        return members.stream().anyMatch(m -> userId.equals(m.getUserId()) && !m.isDeleted());
    }

    public ImCustomListUser getMember(Long userId) {
        return members.stream()
                .filter(m -> userId.equals(m.getUserId()) && !m.isDeleted())
                .findFirst()
                .orElse(null);
    }

    public List<ImCustomListUser> getActiveMembers() {
        return members.stream().filter(m -> !m.isDeleted()).toList();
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

    public String getListName() {
        return listName;
    }

    public void setListName(String listName) {
        this.listName = listName;
    }

    public String getListIcon() {
        return listIcon;
    }

    public void setListIcon(String listIcon) {
        this.listIcon = listIcon;
    }

    public String getListColor() {
        return listColor;
    }

    public void setListColor(String listColor) {
        this.listColor = listColor;
    }

    public Integer getListOrder() {
        return listOrder;
    }

    public void setListOrder(Integer listOrder) {
        this.listOrder = listOrder;
    }

    public Boolean getIsPublic() {
        return isPublic;
    }

    public void setIsPublic(Boolean isPublic) {
        isPublic = isPublic;
    }

    public Boolean getAllowSearch() {
        return allowSearch;
    }

    public void setAllowSearch(Boolean allowSearch) {
        allowSearch = allowSearch;
    }

    public Integer getMaxMembers() {
        return maxMembers;
    }

    public void setMaxMembers(Integer maxMembers) {
        this.maxMembers = maxMembers;
    }

    public Integer getMemberCount() {
        return memberCount;
    }

    public void setMemberCount(Integer memberCount) {
        this.memberCount = memberCount;
    }

    public LocalDateTime getCreateTime() {
        return createTime;
    }

    public void setCreateTime(LocalDateTime createTime) {
        this.createTime = createTime;
    }

    public LocalDateTime getUpdateTime() {
        return updateTime;
    }

    public void setUpdateTime(LocalDateTime updateTime) {
        this.updateTime = updateTime;
    }

    public String getCreateBy() {
        return createBy;
    }

    public void setCreateBy(String createBy) {
        this.createBy = createBy;
    }

    public String getUpdateBy() {
        return updateBy;
    }

    public void setUpdateBy(String updateBy) {
        this.updateBy = updateBy;
    }

    public String getDelFlag() {
        return delFlag;
    }

    public void setDelFlag(String delFlag) {
        this.delFlag = delFlag;
    }

    public String getRemark() {
        return remark;
    }

    public void setRemark(String remark) {
        this.remark = remark;
    }

    public List<ImCustomListUser> getMembers() {
        return members;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (o == null || getClass() != o.getClass()) return false;
        ImCustomList that = (ImCustomList) o;
        return Objects.equals(customListId, that.customListId);
    }

    @Override
    public int hashCode() {
        return Objects.hash(customListId);
    }
}
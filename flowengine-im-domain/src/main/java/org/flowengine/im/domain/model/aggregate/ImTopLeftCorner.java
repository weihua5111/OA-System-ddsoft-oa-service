package org.flowengine.im.domain.model.aggregate;

import org.flowengine.im.domain.model.value.CornerPosition;
import org.flowengine.im.domain.model.value.FrontZone;
import org.flowengine.im.domain.model.value.UrlType;

import java.time.LocalDateTime;
import java.util.Objects;

/**
 * ImTopLeftCorner aggregate root
 * <p>
 * DDD constraints:
 * - Aggregate root is the transactional boundary
 * - Domain logic should be encapsulated here
 * - Immutable value objects for domain invariants
 *
 * @author 陈伟华
 */
public class ImTopLeftCorner {

    private Long id;
    private Long userId;
    private String cornerName;
    private String photo;
    private CornerPosition position;
    /**
     * 前端应用面板分区代码, 取值见 {@link FrontZone}。
     * <p>
     * 20261017-chenweihua-新增。与 {@link #position} 是两套独立语义, 代码不做互相推断;
     * 存 null 或词表外的值时, 读取方统一用 {@link FrontZone#fromCode} 归一化到 top。
     */
    private String frontZone;
    private UrlType urlType;
    private String cornerUrl;
    private String urlContent;
    private Integer cornerOrder;
    private Boolean isEnabled;
    private String showCondition;
    private LocalDateTime startTime;
    private LocalDateTime endTime;
    private Integer clickCount;
    private Integer showCount;
    private LocalDateTime createTime;
    private LocalDateTime updateTime;
    private String createBy;
    private String updateBy;
    private String delFlag;
    private String remark;

    public ImTopLeftCorner() {
    }

    public static ImTopLeftCorner create(
            Long userId,
            String cornerName,
            String photo,
            CornerPosition position,
            UrlType urlType,
            String cornerUrl,
            String urlContent,
            Integer cornerOrder
    ) {
        ImTopLeftCorner corner = new ImTopLeftCorner();
        corner.id = null;
        corner.userId = userId;
        corner.cornerName = cornerName;
        corner.photo = photo;
        corner.position = position != null ? position : CornerPosition.TOP_LEFT;
        // 20261017-chenweihua-新增：未指定前端分区时落 top，与 position 的默认 TOP_LEFT 同向。
        // 调用方若带了分区，会在建好之后 setFrontZone 覆盖（走 FrontZone.fromCode 归一化）。
        corner.frontZone = FrontZone.TOP.code();
        corner.urlType = urlType != null ? urlType : UrlType.LINK;
        corner.cornerUrl = cornerUrl;
        corner.urlContent = urlContent;
        corner.cornerOrder = cornerOrder != null ? cornerOrder : 0;
        corner.isEnabled = true;
        corner.showCondition = null;
        corner.startTime = null;
        corner.endTime = null;
        corner.clickCount = 0;
        corner.showCount = 0;
        corner.createTime = LocalDateTime.now();
        corner.updateTime = LocalDateTime.now();
        corner.createBy = null;
        corner.updateBy = null;
        return corner;
    }

    public void update(
            String cornerName,
            String photo,
            CornerPosition position,
            UrlType urlType,
            String cornerUrl,
            String urlContent,
            Integer cornerOrder,
            Boolean isEnabled,
            String showCondition,
            LocalDateTime startTime,
            LocalDateTime endTime
    ) {
        this.cornerName = cornerName;
        this.photo = photo;
        this.position = position != null ? position : this.position;
        this.urlType = urlType != null ? urlType : this.urlType;
        this.cornerUrl = cornerUrl;
        this.urlContent = urlContent;
        this.cornerOrder = cornerOrder != null ? cornerOrder : this.cornerOrder;
        this.isEnabled = isEnabled != null ? isEnabled : this.isEnabled;
        this.showCondition = showCondition;
        this.startTime = startTime;
        this.endTime = endTime;
        this.updateTime = LocalDateTime.now();
    }

    public void enable() {
        this.isEnabled = true;
        this.updateTime = LocalDateTime.now();
    }

    public void disable() {
        this.isEnabled = false;
        this.updateTime = LocalDateTime.now();
    }

    public void recordClick() {
        this.clickCount = (this.clickCount != null ? this.clickCount : 0) + 1;
        this.updateTime = LocalDateTime.now();
    }

    public void recordShow() {
        this.showCount = (this.showCount != null ? this.showCount : 0) + 1;
        this.updateTime = LocalDateTime.now();
    }

    public boolean isActive() {
        if (!Boolean.TRUE.equals(isEnabled)) {
            return false;
        }
        LocalDateTime now = LocalDateTime.now();
        if (startTime != null && now.isBefore(startTime)) {
            return false;
        }
        if (endTime != null && now.isAfter(endTime)) {
            return false;
        }
        return true;
    }

    // Getters and Setters
    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public Long getUserId() {
        return userId;
    }

    public void setUserId(Long userId) {
        this.userId = userId;
    }

    public String getCornerName() {
        return cornerName;
    }

    public void setCornerName(String cornerName) {
        this.cornerName = cornerName;
    }

    public String getPhoto() {
        return photo;
    }

    public void setPhoto(String photo) {
        this.photo = photo;
    }

    public CornerPosition getPosition() {
        return position;
    }

    public void setPosition(CornerPosition position) {
        this.position = position;
    }

    public String getFrontZone() {
        return frontZone;
    }

    public void setFrontZone(String frontZone) {
        this.frontZone = frontZone;
    }

    /**
     * 取归一化后的前端分区，null/未知值按 {@link FrontZone#TOP} 处理。
     * <p>
     * 20261017-chenweihua-新增。读取方（如 {@code ImAppController.getImAppList}）
     * 一律走这个方法而不是 {@link #getFrontZone()}，避免每个调用方各写一遍兜底规则，
     * 导致同一行数据在不同接口里落到不同分区。
     */
    public FrontZone getFrontZoneOrDefault() {
        return FrontZone.fromCode(frontZone);
    }

    public UrlType getUrlType() {
        return urlType;
    }

    public void setUrlType(UrlType urlType) {
        this.urlType = urlType;
    }

    public String getCornerUrl() {
        return cornerUrl;
    }

    public void setCornerUrl(String cornerUrl) {
        this.cornerUrl = cornerUrl;
    }

    public String getUrlContent() {
        return urlContent;
    }

    public void setUrlContent(String urlContent) {
        this.urlContent = urlContent;
    }

    public Integer getCornerOrder() {
        return cornerOrder;
    }

    public void setCornerOrder(Integer cornerOrder) {
        this.cornerOrder = cornerOrder;
    }

    public Boolean getIsEnabled() {
        return isEnabled;
    }

    public void setIsEnabled(Boolean isEnabled) {
        this.isEnabled = isEnabled;
    }

    public String getShowCondition() {
        return showCondition;
    }

    public void setShowCondition(String showCondition) {
        this.showCondition = showCondition;
    }

    public LocalDateTime getStartTime() {
        return startTime;
    }

    public void setStartTime(LocalDateTime startTime) {
        this.startTime = startTime;
    }

    public LocalDateTime getEndTime() {
        return endTime;
    }

    public void setEndTime(LocalDateTime endTime) {
        this.endTime = endTime;
    }

    public Integer getClickCount() {
        return clickCount;
    }

    public void setClickCount(Integer clickCount) {
        this.clickCount = clickCount;
    }

    public Integer getShowCount() {
        return showCount;
    }

    public void setShowCount(Integer showCount) {
        this.showCount = showCount;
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

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (o == null || getClass() != o.getClass()) return false;
        ImTopLeftCorner that = (ImTopLeftCorner) o;
        return Objects.equals(id, that.id);
    }

    @Override
    public int hashCode() {
        return Objects.hash(id);
    }
}

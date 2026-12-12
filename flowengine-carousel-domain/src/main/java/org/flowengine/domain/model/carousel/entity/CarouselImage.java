package org.flowengine.domain.model.carousel.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;
import lombok.experimental.Accessors;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 轮播图图片实体
 * 迁移自 jeespring-framework CarouselImage
 */
@Data
@Accessors(chain = true)
@TableName("sys_carousel_image")
public class CarouselImage implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /** 图片ID */
    @TableId(type = IdType.AUTO)
    private Long id;

    /** 轮播图ID */
    private Long carouselId;

    /** 图片URL */
    private String imageUrl;

    /** 图片描述 */
    private String description;

    /** 是否显示描述 */
    private Boolean showDescription;

    /** 跳转链接 */
    private String linkUrl;

    /** 打开方式：current-当前窗口，new-新窗口 */
    private String openMode;

    /** 排序号 */
    private Integer sortOrder;

    /** 状态：0-禁用，1-启用 */
    private Integer status;

    /** 备注 */
    private String remark;

    /** 创建者 */
    @TableField(fill = FieldFill.INSERT)
    private String createBy;

    /** 创建时间 */
    @TableField(fill = FieldFill.INSERT)
    private LocalDateTime createTime;

    /** 更新者 */
    @TableField(fill = FieldFill.INSERT_UPDATE)
    private String updateBy;

    /** 更新时间 */
    @TableField(fill = FieldFill.INSERT_UPDATE)
    private LocalDateTime updateTime;

    /** 删除标志（数据库 char(1)：0存在，1删除） */
    @TableLogic(value = "0", delval = "1")
    private String delFlag;

    /** 租户编号 */
    private String tenantCode;

    /**
     * 创建轮播图图片
     */
    public static CarouselImage create(Long carouselId, String imageUrl) {
        CarouselImage image = new CarouselImage();
        image.setCarouselId(carouselId);
        image.setImageUrl(imageUrl);
        image.setStatus(1);
        image.setSortOrder(0);
        image.setShowDescription(false);
        image.setOpenMode("current");
        return image;
    }

    /**
     * 更新图片信息
     */
    public void updateInfo(String imageUrl, String description, Boolean showDescription, 
                          String linkUrl, String openMode) {
        if (imageUrl != null) this.imageUrl = imageUrl;
        if (description != null) this.description = description;
        if (showDescription != null) this.showDescription = showDescription;
        if (linkUrl != null) this.linkUrl = linkUrl;
        if (openMode != null) this.openMode = openMode;
    }

    /**
     * 更新排序号
     */
    public void updateSortOrder(Integer sortOrder) {
        this.sortOrder = sortOrder;
    }

    /**
     * 更新状态
     */
    public void updateStatus(Integer status) {
        this.status = status;
    }

    /**
     * 创建期初始化：展示项按入参<b>无条件覆盖</b>工厂缺省（null 同样覆盖，
     * 沿用 addImage 用例存量口径），并记录创建人与创建时间。
     */
    public void initForCreate(String description, Boolean showDescription, String linkUrl,
                              String openMode, Integer sortOrder, String createBy) {
        this.description = description;
        this.showDescription = showDescription;
        this.linkUrl = linkUrl;
        this.openMode = openMode;
        this.sortOrder = sortOrder;
        this.createBy = createBy;
        this.createTime = LocalDateTime.now();
    }

    /**
     * 编辑覆盖：图片信息 patch（null 不改），排序号与状态仅非 null 时生效，
     * 记录更新人与更新时间。判定与赋值全部针对入参新值，而非 this 旧值。
     */
    public void applyUpdate(String imageUrl, String description, Boolean showDescription,
                            String linkUrl, String openMode, Integer sortOrder, Integer status,
                            String updateBy) {
        updateInfo(imageUrl, description, showDescription, linkUrl, openMode);
        if (sortOrder != null) {
            updateSortOrder(sortOrder);
        }
        if (status != null) {
            updateStatus(status);
        }
        this.updateBy = updateBy;
        this.updateTime = LocalDateTime.now();
    }

    /**
     * 排序落位：写入排序号并刷新更新时间（批量排序用例专用）。
     */
    public void applySortOrder(Integer sortOrder) {
        this.sortOrder = sortOrder;
        this.updateTime = LocalDateTime.now();
    }

    /**
     * 归属守卫：防止篡改请求把其他轮播图的图片混入当前轮播图的排序序列。
     */
    public void requireBelongsTo(Long carouselId) {
        if (!carouselId.equals(this.carouselId)) {
            throw new IllegalArgumentException("图片不属于当前轮播图: " + this.id);
        }
    }

    /**
     * 标记为已删除
     */
    public void markDeleted() {
        this.delFlag = "1";
    }
}

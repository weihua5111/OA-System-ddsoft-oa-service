package org.flowengine.domain.model.carousel.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;
import lombok.experimental.Accessors;

import java.io.Serial;
import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 轮播图实体
 * 迁移自 jeespring-framework Carousel
 */
@Data
@Accessors(chain = true)
@TableName("sys_carousel")
public class Carousel implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /** 轮播图ID */
    @TableId(type = IdType.AUTO)
    private Long id;

    /** 轮播图名称 */
    private String name;

    /** 样式ID：1-通栏轮播，2-多图网格，3-普通轮播，4-图文网格 */
    private Integer styleId;

    /** 网格列数（样式2和4使用） */
    private Integer gridColumns;

    /** 是否自动播放 */
    private Boolean autoPlay;

    /** 显示时间（毫秒） */
    private Integer displayTime;

    /** 切换速度（秒） */
    private BigDecimal transitionSpeed;

    /** 状态：0-禁用，1-启用 */
    private Integer status;

    /** 排序号 */
    private Integer sortOrder;

    /** 备注 */
    private String remark;

    /** 图片数量（列表查询统计字段，不持久化） */
    @TableField(exist = false)
    private Integer imageCount;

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
     * 创建轮播图
     */
    public static Carousel create(String name, Integer styleId) {
        Carousel carousel = new Carousel();
        carousel.setName(name);
        carousel.setStyleId(styleId);
        carousel.setStatus(1);
        carousel.setSortOrder(0);
        carousel.setAutoPlay(true);
        carousel.setDisplayTime(3000);
        carousel.setTransitionSpeed(BigDecimal.valueOf(0.5));
        return carousel;
    }

    /**
     * 更新基本信息
     */
    public void updateBasicInfo(String name, Integer styleId, Integer gridColumns, 
                               Boolean autoPlay, Integer displayTime, BigDecimal transitionSpeed) {
        if (name != null) this.name = name;
        if (styleId != null) this.styleId = styleId;
        if (gridColumns != null) this.gridColumns = gridColumns;
        if (autoPlay != null) this.autoPlay = autoPlay;
        if (displayTime != null) this.displayTime = displayTime;
        if (transitionSpeed != null) this.transitionSpeed = transitionSpeed;
    }

    /**
     * 更新状态
     */
    public void updateStatus(Integer status) {
        this.status = status;
    }

    /**
     * 创建期初始化：配置项按入参<b>无条件覆盖</b>工厂缺省（null 同样覆盖，
     * 沿用 add 用例存量口径），并记录创建人与创建时间。
     */
    public void initForCreate(Integer gridColumns, Boolean autoPlay, Integer displayTime,
                              BigDecimal transitionSpeed, String remark, String createBy) {
        this.gridColumns = gridColumns;
        this.autoPlay = autoPlay;
        this.displayTime = displayTime;
        this.transitionSpeed = transitionSpeed;
        this.remark = remark;
        this.createBy = createBy;
        this.createTime = LocalDateTime.now();
    }

    /**
     * 编辑覆盖：基本信息 patch（null 不改），状态与备注仅非 null 时生效，
     * 记录更新人与更新时间。判定与赋值全部针对入参新值，而非 this 旧值。
     */
    public void applyUpdate(String name, Integer styleId, Integer gridColumns, Boolean autoPlay,
                            Integer displayTime, BigDecimal transitionSpeed, Integer status,
                            String remark, String updateBy) {
        updateBasicInfo(name, styleId, gridColumns, autoPlay, displayTime, transitionSpeed);
        if (status != null) {
            updateStatus(status);
        }
        if (remark != null) {
            this.remark = remark;
        }
        this.updateBy = updateBy;
        this.updateTime = LocalDateTime.now();
    }

    /**
     * 标记为已删除
     */
    public void markDeleted() {
        this.delFlag = "1";
    }
}

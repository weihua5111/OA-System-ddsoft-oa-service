package org.flowengine.admin.domain.model.business.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;
import lombok.experimental.Accessors;

import java.io.Serial;
import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 轮播图实体（与 PostgreSQL sys_carousel 表结构保持一致）
 *
 * <p>2026-08-08 修复：原实体字段（title/image/url/link/type/sort/extend1-3/tenant_id）与实际表
 * 列（style_id/grid_columns/auto_play/display_time/transition_speed/sort_order/tenant_code 等）
 * 不匹配，MyBatis Plus 自动生成 SELECT/ORDER BY 时引用不存在的列触发
 * PSQLException: column "title" does not exist。本类已按真实表结构重写。</p>
 *
 * @author 陈伟华
 */
@Data
@Accessors(chain = true)
@TableName("sys_carousel")
public class CarouselEntity implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    // ==================== 主键 ====================
    /** 轮播图ID（PostgreSQL IDENTITY 自增） */
    @TableId(type = IdType.ASSIGN_ID)
    private Long id;

    // ==================== 基本信息 ====================
    /** 轮播图名称（NOT NULL） */
    private String name;

    // ==================== 样式配置 ====================
    /** 样式：1-通栏 2-多图网格 3-普通 4-图文网格 */
    private Integer styleId;

    /** 网格列数（样式2和4使用） */
    private Integer gridColumns;

    /** 是否自动播放 */
    private Boolean autoPlay;

    /** 显示时间（毫秒，默认3000） */
    private Integer displayTime;

    /** 切换速度（秒，默认0.50） */
    private BigDecimal transitionSpeed;

    // ==================== 状态配置 ====================
    /** 状态：0-禁用，1-启用 */
    private Integer status;

    // ==================== 排序配置 ====================
    /** 排序值（升序，数值小者靠前） */
    private Integer sortOrder;

    // ==================== 通用字段 ====================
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

    /** 删除标志（0-未删除，1-已删除） */
    @TableLogic
    private String delFlag;

    /** 租户编号（多租户隔离） */
    private String tenantCode;

    // 显式 getter/setter（解决 JDK 25 下 Lombok @Data 生成的 getter 返回类型异常问题）
    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }

    public String getName() { return name; }
    public void setName(String name) { this.name = name; }

    public Integer getStyleId() { return styleId; }
    public void setStyleId(Integer styleId) { this.styleId = styleId; }

    public Integer getGridColumns() { return gridColumns; }
    public void setGridColumns(Integer gridColumns) { this.gridColumns = gridColumns; }

    public Boolean getAutoPlay() { return autoPlay; }
    public void setAutoPlay(Boolean autoPlay) { this.autoPlay = autoPlay; }

    public Integer getDisplayTime() { return displayTime; }
    public void setDisplayTime(Integer displayTime) { this.displayTime = displayTime; }

    public BigDecimal getTransitionSpeed() { return transitionSpeed; }
    public void setTransitionSpeed(BigDecimal transitionSpeed) { this.transitionSpeed = transitionSpeed; }

    public Integer getStatus() { return status; }
    public void setStatus(Integer status) { this.status = status; }

    public Integer getSortOrder() { return sortOrder; }
    public void setSortOrder(Integer sortOrder) { this.sortOrder = sortOrder; }

    public String getRemark() { return remark; }
    public void setRemark(String remark) { this.remark = remark; }

    public String getCreateBy() { return createBy; }
    public void setCreateBy(String createBy) { this.createBy = createBy; }

    public LocalDateTime getCreateTime() { return createTime; }
    public void setCreateTime(LocalDateTime createTime) { this.createTime = createTime; }

    public String getUpdateBy() { return updateBy; }
    public void setUpdateBy(String updateBy) { this.updateBy = updateBy; }

    public LocalDateTime getUpdateTime() { return updateTime; }
    public void setUpdateTime(LocalDateTime updateTime) { this.updateTime = updateTime; }

    public String getDelFlag() { return delFlag; }
    public void setDelFlag(String delFlag) { this.delFlag = delFlag; }

    public String getTenantCode() { return tenantCode; }
    public void setTenantCode(String tenantCode) { this.tenantCode = tenantCode; }

    // ==================== 常量定义 ====================
    /** 状态：禁用 */
    public static final int STATUS_DISABLED = 0;
    /** 状态：启用 */
    public static final int STATUS_ENABLED = 1;

    /** 默认排序起始值 */
    public static final int DEFAULT_SORT = 0;
}
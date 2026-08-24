package org.flowengine.admin.domain.model.library.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;
import lombok.experimental.Accessors;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 知识库实体
 *
 * @author 陈伟华
 */
@Data
@Accessors(chain = true)
@TableName("sys_library")
public class LibraryPO implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    // ==================== 主键 ====================
    @TableId(type = IdType.ASSIGN_ID)
    private Long id;

    // ==================== 基本信息 ====================
    /** 知识库名称 */
    private String libraryName;

    /** 知识库编码 */
    private String libraryCode;

    /** 知识库描述 */
    private String description;

    /** 封面图片 */
    private String coverImage;

    /** 分类 */
    private String category;

    /** 标签（逗号分隔） */
    private String tags;

    // ==================== 内容配置 ====================
    /** 知识库简介 */
    private String summary;

    /** 允许外链 */
    private String allowExternal;

    // ==================== 统计信息 ====================
    /** 浏览次数 */
    private Long viewCount;

    /** 点赞次数 */
    private Long likeCount;

    /** 收藏次数 */
    private Long collectCount;

    /** 文档数量 */
    private Integer documentCount;

    // ==================== 状态配置 ====================
    /** 状态：draft-草稿，published-已发布，offline-已下架 */
    private String status;

    /** 发布状态：0-未发布，1-已发布 */
    private Integer publishStatus;

    /** 访问权限：public-公开，private-私有，internal-内部 */
    private String accessLevel;

    // ==================== 时间信息 ====================
    /** 发布时间 */
    private LocalDateTime publishTime;

    /** 下架时间 */
    private LocalDateTime offlineTime;

    // ==================== 排序配置 ====================
    /** 排序 */
    private Integer sort;

    // ==================== 扩展配置 ====================
    /** 扩展字段1 */
    private String extend1;

    /** 扩展字段2 */
    private String extend2;

    /** 扩展字段3 */
    private String extend3;

    // ==================== 通用字段 ====================
    /** 备注 */
    private String remark;

    /** 租户ID */
    private Long tenantId;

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

    /** 删除标志，0-未删除，1-已删除 */
    @TableLogic
    private String delFlag;

    // ==================== 常量定义 ====================
    public static final String STATUS_DRAFT = "draft";
    public static final String STATUS_PUBLISHED = "published";
    public static final String STATUS_OFFLINE = "offline";

    public static final String ACCESS_PUBLIC = "public";
    public static final String ACCESS_PRIVATE = "private";
    public static final String ACCESS_INTERNAL = "internal";
}


package org.flowengine.library.api.application.dto;

import lombok.Data;
import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 知识库详情DTO
 */
@Data
public class LibraryDetailDTO implements Serializable {

    private static final long serialVersionUID = 1L;

    /** 主键ID */
    private String id;

    /** 知识库名称 */
    private String name;

    /** 知识库编码 */
    private String code;

    /** 分类ID */
    private String categoryId;

    /** 分类名称 */
    private String categoryName;

    /** 封面图片 */
    private String coverImage;

    /** 描述 */
    private String description;

    /** 排序 */
    private Integer sort;

    /** 状态(0-草稿 1-已发布) */
    private Integer status;

    /** 访问次数 */
    private Long visitCount;

    /** 收藏次数 */
    private Long favoriteCount;

    /** 文档数量 */
    private Long documentCount;

    /** 允许评论(0-否 1-是) */
    private Integer allowComment;

    /** 允许分享(0-否 1-是) */
    private Integer allowShare;

    /** 权限类型(1-公开 2-部门 3-私有) */
    private Integer permissionType;

    /** 可见部门ID列表(JSON字符串) */
    private String visibleDepts;

    /** 可见用户ID列表(JSON字符串) */
    private String visibleUsers;

    /** 标签列表 */
    private String tags;

    /** 备注 */
    private String remarks;

    /** 创建者 */
    private String createBy;

    /** 创建时间 */
    private LocalDateTime createTime;

    /** 更新者 */
    private String updateBy;

    /** 更新时间 */
    private LocalDateTime updateTime;
}

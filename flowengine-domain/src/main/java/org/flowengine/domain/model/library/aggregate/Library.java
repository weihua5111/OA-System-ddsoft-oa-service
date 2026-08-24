package org.flowengine.domain.model.library.aggregate;

import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 知识库实体
 *
 * @author 陈伟华
 * @since JDK 25
 * @note 20260409-AI优化：移除 MyBatis-Plus 注解，保持领域模型纯净
 */
@Data
public class Library implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /** 主键ID */
    private String id;

    /** 知识库名称 */
    private String libraryName;

    /** 知识库编码 */
    private String libraryCode;

    /** 分类ID */
    private String categoryId;

    /** 封面图 */
    private String coverImage;

    /** 简介描述 */
    private String description;

    /** 文档数量 */
    private Integer docCount;

    /** 浏览次数 */
    private Integer viewCount;

    /** 收藏次数 */
    private Integer collectCount;

    /** 分享次数 */
    private Integer shareCount;

    /** 标签,逗号分隔 */
    private String tags;

    /** 是否精选: 0-否 1-是 */
    private String isFeatured;

    /** 是否置顶: 0-否 1-是 */
    private String isTop;

    /** 发布状态: 0-草稿 1-已发布 2-已下架 */
    private String publishStatus;

    /** 发布时间 */
    private LocalDateTime publishTime;

    /** 创建用户ID */
    private Long userId;

    /** 创建用户名 */
    private String userName;

    /** 部门ID */
    private Long deptId;

    /** 部门名称 */
    private String deptName;

    /** 来源: manual-手动 create-创作 import-导入 */
    private String source;

    /** 外部链接 */
    private String externalUrl;

    /** 状态: 0-禁用 1-启用 */
    private String status;

    /** 创建者 */
    private String createBy;

    /** 创建时间 */
    private LocalDateTime createTime;

    /** 更新者 */
    private String updateBy;

    /** 更新时间 */
    private LocalDateTime updateTime;

    /** 删除标志: 0-正常 1-删除 */
    private String delFlag;

    /** 备注 */
    private String remark;
}

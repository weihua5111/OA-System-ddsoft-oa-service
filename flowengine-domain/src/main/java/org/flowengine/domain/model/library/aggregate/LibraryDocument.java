package org.flowengine.domain.model.library.aggregate;

import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 知识库文档实体
 *
 * @author 陈伟华
 * @since JDK 25
 * @note 20260409-AI优化：移除 MyBatis-Plus 注解，保持领域模型纯净
 */
@Data
public class LibraryDocument implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /** 主键ID */
    private String id;

    /** 知识库ID */
    private String libraryId;

    /** 父文档ID */
    private String parentId;

    /** 祖级列表 */
    private String ancestors;

    /** 文档标题 */
    private String docTitle;

    /** 文档副标题 */
    private String docSubtitle;

    /** 文档类型: markdown/html/word/excel/ppt/pdf */
    private String docType;

    /** 分类ID */
    private String categoryId;

    /** 封面图 */
    private String coverImage;

    /** 摘要简介 */
    private String summary;

    /** 文档内容 */
    private String content;

    /** 文件URL(用于附件) */
    private String fileUrl;

    /** 文件名 */
    private String fileName;

    /** 文件大小(字节) */
    private Long fileSize;

    /** 文件存储路径 */
    private String filePath;

    /** 缩略图URL */
    private String thumbnailUrl;

    /** 字数 */
    private Integer wordCount;

    /** 页数 */
    private Integer pageCount;

    /** 排序 */
    private Integer sort;

    /** 层级深度 */
    private Integer level;

    /** 浏览次数 */
    private Integer viewCount;

    /** 下载次数 */
    private Integer downloadCount;

    /** 收藏次数 */
    private Integer collectCount;

    /** 评论次数 */
    private Integer commentCount;

    /** 点赞次数 */
    private Integer likeCount;

    /** 分享次数 */
    private Integer shareCount;

    /** 标签 */
    private String tags;

    /** 是否公开: 0-私有 1-公开 */
    private String isPublic;

    /** 允许评论: 0-否 1-是 */
    private String allowComment;

    /** 允许下载: 0-否 1-是 */
    private String allowDownload;

    /** 所需积分 */
    private Integer requirePoints;

    /** 是否精选 */
    private String isFeatured;

    /** 是否置顶 */
    private String isTop;

    /** 是否锁定 */
    private String isLock;

    /** 访问密码 */
    private String lockPassword;

    /** 发布状态: 0-草稿 1-已发布 2-待审核 3-已下架 */
    private String publishStatus;

    /** 审核状态: 0-待审核 1-通过 2-驳回 */
    private String auditStatus;

    /** 审核备注 */
    private String auditRemark;

    /** 审核时间 */
    private LocalDateTime auditTime;

    /** 审核人ID */
    private Long auditorId;

    /** 审核人 */
    private String auditorName;

    /** 发布时间 */
    private LocalDateTime publishTime;

    /** 用户ID */
    private Long userId;

    /** 用户名 */
    private String userName;

    /** 用户头像 */
    private String userAvatar;

    /** 部门ID */
    private Long deptId;

    /** 部门名称 */
    private String deptName;

    /** 来源 */
    private String source;

    /** 来源ID */
    private String sourceId;

    /** SEO标题 */
    private String seoTitle;

    /** SEO关键字 */
    private String seoKeywords;

    /** SEO描述 */
    private String seoDescription;

    /** 版本号 */
    private Integer version;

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

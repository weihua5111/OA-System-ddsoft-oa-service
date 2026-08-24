package org.flowengine.domain.model.library.aggregate;

import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 电子书章节实体
 *
 * @author 陈伟华
 * @since JDK 25
 * @note 20260409-AI优化：移除 MyBatis-Plus 注解，保持领域模型纯净
 */
@Data
public class EbookChapter implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /** 主键ID */
    private String id;

    /** 电子书ID */
    private String ebookId;

    /** 父章节ID */
    private String parentId;

    /** 祖级列表 */
    private String ancestors;

    /** 章节标题 */
    private String chapterTitle;

    /** 章节序号 */
    private Integer chapterNum;

    /** 章节类型: chapter-章 section-节 */
    private String chapterType;

    /** 章节封面 */
    private String coverImage;

    /** 章节摘要 */
    private String summary;

    /** 章节内容 */
    private String content;

    /** 文件URL */
    private String fileUrl;

    /** 起始页 */
    private Integer pageStart;

    /** 结束页 */
    private Integer pageEnd;

    /** 字数 */
    private Integer wordCount;

    /** 排序 */
    private Integer sort;

    /** 层级 */
    private Integer level;

    /** 是否免费试读: 0-否 1-是 */
    private String isFree;

    /** 是否锁定 */
    private String isLock;

    /** 阅读次数 */
    private Integer readCount;

    /** 点赞次数 */
    private Integer likeCount;

    /** 评论次数 */
    private Integer commentCount;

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

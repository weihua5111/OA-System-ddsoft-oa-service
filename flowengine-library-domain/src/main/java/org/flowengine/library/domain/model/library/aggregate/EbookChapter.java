package org.flowengine.library.domain.model.library.aggregate;

import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 电子书章节聚合根（DDD 领域模型）
 *
 * @author 陈伟华
 * @since JDK 25
 */
@Data
public class EbookChapter implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    private Long id;
    private Long ebookId;
    private String parentId;
    private String ancestors;
    private String title;
    private Integer chapterNum;
    private String chapterType;
    private String coverImage;
    private String summary;
    private String content;
    private String fileUrl;
    private Integer pageStart;
    private Integer pageEnd;
    private Integer wordCount;
    private Integer sort;
    private Integer level;
    private String isFree;
    private String isLock;
    private Integer readCount;
    private Integer likeCount;
    private Integer commentCount;
    private String createBy;
    private LocalDateTime createTime;
    private String updateBy;
    private LocalDateTime updateTime;
    private Integer delFlag;
    private String remark;
}

package org.flowengine.library.domain.model.library.aggregate;

import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 知识库文档聚合根（DDD 领域模型）
 *
 * @author 陈伟华
 * @since JDK 25
 */
@Data
public class LibraryDocument implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    private String id;
    private String libraryId;
    private String parentId;
    private String ancestors;
    private String title;
    private String code;
    private String categoryId;
    private String docType;
    private String coverImage;
    private String summary;
    private String content;
    private Integer sort;
    private Integer level;
    private Long visitCount;
    private Long likeCount;
    private Long commentCount;
    private Integer version;
    private String source;
    private String author;
    private String keywords;
    private String tags;
    private String attachments;
    private String remarks;
    private String createBy;
    private LocalDateTime createTime;
    private String updateBy;
    private LocalDateTime updateTime;
    private Integer delFlag;
}

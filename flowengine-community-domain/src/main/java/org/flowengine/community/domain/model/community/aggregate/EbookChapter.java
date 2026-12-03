package org.flowengine.community.domain.model.community.aggregate;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;
/** EbookChapter（domain 模型，字段严格对齐 EbookChapterPO）。 */

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class EbookChapter {

    private Long id;
    private String createBy;
    private LocalDateTime createTime;
    private String updateBy;
    private LocalDateTime updateTime;
    private String delFlag;
    private String tenantCode;
    private Long ebookId;
    private Integer chapterNo;
    private String title;
    private String chapterTitle;
    private String content;
    private String chapterContent;
    private Integer wordCount;
    private Integer sort;
    private String filePath;
    private String fileSize;
    private String duration;
    private Integer chapterOrder;
}

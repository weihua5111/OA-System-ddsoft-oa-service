package org.flowengine.community.domain.model.community.aggregate;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;
/** CollectedWorkChapter（domain 模型，字段严格对齐 CollectedWorkChapterPO）。 */

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CollectedWorkChapter {

    private Long id;
    private Long workId;
    private String title;
    private String content;
    private Integer sortOrder;
    private Integer wordCount;
    private Integer readCount;
    private Integer likeCount;
    private String isFree;
    private String status;
    private String createBy;
    private LocalDateTime createTime;
    private String updateBy;
    private LocalDateTime updateTime;
    private String delFlag;
}

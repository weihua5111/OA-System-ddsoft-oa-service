package org.flowengine.community.domain.model.community.aggregate;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;
/** EbookShelf（domain 模型，字段严格对齐 EbookShelfPO）。 */

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class EbookShelf {

    private Long id;
    private String createBy;
    private LocalDateTime createTime;
    private String updateBy;
    private LocalDateTime updateTime;
    private String delFlag;
    private String tenantCode;
    private String userId;
    private Long ebookId;
    private Long currentChapterId;
    private Integer readProgress;
    private LocalDateTime lastReadTime;
}

package org.flowengine.community.domain.model.info.aggregate;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;
/** InfoArticleRead（domain 模型，字段严格对齐 InfoArticleReadPO）。 */

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class InfoArticleRead {

    private Long id;
    private String articleId;
    private String userId;
    private LocalDateTime readTime;
}

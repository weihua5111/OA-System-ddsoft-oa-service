package org.flowengine.community.domain.model.info.aggregate;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;
/** InfoArticleCollection（domain 模型，字段严格对齐 InfoArticleCollectionPO）。 */

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class InfoArticleCollection {

    private Long id;
    private String articleId;
    private String userId;
    private String userName;
    private LocalDateTime createTime;
}

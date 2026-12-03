package org.flowengine.community.domain.model.community.aggregate;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;
/** EbookFavorite（domain 模型，字段严格对齐 EbookFavoritePO）。 */

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class EbookFavorite {

    private Long id;
    private String createBy;
    private LocalDateTime createTime;
    private String updateBy;
    private LocalDateTime updateTime;
    private String delFlag;
    private String tenantCode;
    private String userId;
    private Long ebookId;
    private LocalDateTime favoriteTime;
}

package org.flowengine.im.infrastructure.persistence.po;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

/**
 * P1-5: 搜索历史（表 im_message_search_history）
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ImMessageSearchHistoryPO {
    private String id;
    private String userId;
    private String keyword;
    private Integer searchCount;
    private LocalDateTime lastSearchTime;
    private LocalDateTime createTime;
}

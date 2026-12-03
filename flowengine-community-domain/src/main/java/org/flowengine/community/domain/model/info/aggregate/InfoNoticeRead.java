package org.flowengine.community.domain.model.info.aggregate;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;
/** InfoNoticeRead（domain 模型，字段严格对齐 InfoNoticeReadPO）。 */

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class InfoNoticeRead {

    private Long id;
    private Long noticeId;
    private String userId;
    private LocalDateTime readTime;
}

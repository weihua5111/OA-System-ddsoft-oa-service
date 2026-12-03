package org.flowengine.community.domain.model.community.aggregate;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;
/** CommunityActivity（domain 模型，字段严格对齐 CommunityActivityPO）。 */

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CommunityActivity {

    private Long id;
    private String title;
    private String content;
    private String coverUrl;
    private LocalDateTime startTime;
    private LocalDateTime endTime;
    private String location;
    private Integer maxParticipants;
    private Integer currentParticipants;
    private String activityType;
    private String status;
    private String isAward;
    private String awardContent;
    private String createBy;
    private LocalDateTime createTime;
    private String updateBy;
    private LocalDateTime updateTime;
    private String delFlag;
    private String tenantCode;
}

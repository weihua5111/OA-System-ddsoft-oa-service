package org.flowengine.community.domain.model.community.aggregate;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;
/** CommunityWeibo（domain 模型，字段严格对齐 CommunityWeiboPO）。 */

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CommunityWeibo {

    private Long id;
    private String userId;
    private String userName;
    private String userPhoto;
    private String content;
    private String imageUrls;
    private String videoUrl;
    private String atUserIds;
    private String atUserNames;
    private String topicIds;
    private String topicNames;
    private String location;
    private Long forwardId;
    private String forwardUserId;
    private String forwardContent;
    private Integer likeCount;
    private Integer commentCount;
    private Integer forwardCount;
    private Integer readCount;
    private String status;
    private String createBy;
    private LocalDateTime createTime;
    private String updateBy;
    private LocalDateTime updateTime;
    private String delFlag;
    private String tenantCode;
}

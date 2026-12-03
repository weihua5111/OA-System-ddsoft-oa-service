package org.flowengine.community.domain.model.community.aggregate;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;
/** CommunityUserInfo（domain 模型，字段严格对齐 CommunityUserInfoPO）。 */

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CommunityUserInfo {

    private Long id;
    private String userId;
    private String userName;
    private String userPhoto;
    private Integer followCount;
    private Integer fansCount;
    private Integer articleCount;
    private Integer likeCount;
    private Integer commentCount;
    private LocalDateTime createTime;
    private String tenantCode;
}

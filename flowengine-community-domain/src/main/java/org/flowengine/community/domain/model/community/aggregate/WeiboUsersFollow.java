package org.flowengine.community.domain.model.community.aggregate;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;
/** WeiboUsersFollow（domain 模型，字段严格对齐 WeiboUsersFollowPO）。 */

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class WeiboUsersFollow {

    private Long id;
    private String userId;
    private String followUserId;
    private String followUserName;
    private LocalDateTime createTime;
    private String tenantCode;
}

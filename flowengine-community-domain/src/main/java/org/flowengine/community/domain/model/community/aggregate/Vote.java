package org.flowengine.community.domain.model.community.aggregate;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;
/** Vote（domain 模型，字段严格对齐 VotePO）。 */

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class Vote {

    private Long id;
    private String title;
    private String explainText;
    private Integer state;
    private LocalDateTime startTime;
    private LocalDateTime endTime;
    private Integer authAllUser;
    private Integer everydayMaxNum;
    private String submitState;
    private String showContent;
    private String createUser;
    private String createUserName;
    private String createUserPhoto;
    private String backgroundPhoto;
    private String activityId;
    private Integer currentParticipants;
    private String createBy;
    private LocalDateTime createTime;
    private String updateBy;
    private LocalDateTime updateTime;
    private String delFlag;
    private String tenantCode;
}

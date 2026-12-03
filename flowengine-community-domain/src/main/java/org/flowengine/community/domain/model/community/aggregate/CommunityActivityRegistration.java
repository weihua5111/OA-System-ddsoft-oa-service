package org.flowengine.community.domain.model.community.aggregate;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;
/** CommunityActivityRegistration（domain 模型，字段严格对齐 CommunityActivityRegistrationPO）。 */

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CommunityActivityRegistration {

    private Long id;
    private Long activityId;
    private String userId;
    private String userName;
    private String userPhoto;
    private String realName;
    private String phone;
    private String email;
    private String company;
    private String department;
    private String jobTitle;
    private String remarks;
    private LocalDateTime registrationTime;
    private String status;
    private String createBy;
    private LocalDateTime createTime;
    private String updateBy;
    private LocalDateTime updateTime;
    private String delFlag;
    private String tenantCode;
}

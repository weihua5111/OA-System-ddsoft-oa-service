package org.flowengine.workflow.application.workflow.dto;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * 兼容层用户信息（对应oa-jees…系统 userInfo 片段）
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class TaskUserProfile {
    private Long userId;
    private String loginName;
    private String nickName;
    private String deptName;
}

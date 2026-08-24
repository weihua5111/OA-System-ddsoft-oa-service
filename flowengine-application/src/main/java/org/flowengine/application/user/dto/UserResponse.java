package org.flowengine.application.user.dto;

import lombok.Builder;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 20260324-陈伟华-新增：用户响应 DTO
 *
 * @author ChenWeihua
 */
@Data
@Builder
public class UserResponse {

    private Long userId;
    private String tenantId;
    private Long deptId;
    private String userName;
    private String nickName;
    private String email;
    private String phonenumber;
    private String gender;
    private String avatar;
    private String status;
    private String loginIp;
    private LocalDateTime loginDate;
    private String remark;
    private LocalDateTime createTime;
    private LocalDateTime updateTime;
}

package org.flowengine.application.user.dto;

import jakarta.validation.constraints.Size;
import lombok.Data;

/**
 * 20260324-陈伟华-新增：更新用户资料请求 DTO
 *
 * @author ChenWeihua
 */
@Data
public class UpdateUserProfileCommand {

    private Long userId;

    @Size(max = 30, message = "昵称长度不能超过30")
    private String nickName;

    @Size(max = 50, message = "邮箱长度不能超过50")
    private String email;

    @Size(max = 20, message = "手机号长度不能超过20")
    private String phonenumber;

    private String gender;
    private String updateBy;
}

package org.flowengine.application.user.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;

/**
 * 20260324-陈伟华-新增：创建用户请求 DTO
 *
 * @author ChenWeihua
 */
@Data
public class CreateUserCommand {

    @NotBlank(message = "用户名不能为空")
    @Size(min = 2, max = 30, message = "用户名长度必须在2-30之间")
    private String userName;

    @NotBlank(message = "昵称不能为空")
    @Size(max = 30, message = "昵称长度不能超过30")
    private String nickName;

    @Size(max = 50, message = "邮箱长度不能超过50")
    private String email;

    @Size(max = 20, message = "手机号长度不能超过20")
    private String phonenumber;

    @NotBlank(message = "密码不能为空")
    private String password;

    private String tenantId;
    private Long deptId;
    private String gender;
    private String createBy;
}

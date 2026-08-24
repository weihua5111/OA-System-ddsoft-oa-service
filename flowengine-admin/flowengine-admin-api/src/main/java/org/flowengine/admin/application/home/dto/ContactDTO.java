package org.flowengine.admin.application.home.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;

/**
 * 通讯录联系人DTO
 *
 * @author 陈伟华
 * @since JDK 25
 */
@Data
@Schema(description = "通讯录联系人DTO")
public class ContactDTO implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @Schema(description = "用户ID")
    private Long userId;

    @Schema(description = "用户名")
    private String username;

    @Schema(description = "昵称")
    private String nickName;

    @Schema(description = "真实姓名")
    private String realName;

    @Schema(description = "手机号")
    private String phone;

    @Schema(description = "办公电话")
    private String officePhone;

    @Schema(description = "邮箱")
    private String email;

    @Schema(description = "头像URL")
    private String avatar;

    @Schema(description = "性别: 0-未知, 1-男, 2-女")
    private Integer sex;

    @Schema(description = "部门ID")
    private Long deptId;

    @Schema(description = "部门名称")
    private String deptName;

    @Schema(description = "岗位")
    private String post;

    @Schema(description = "工号")
    private String empNo;

    @Schema(description = "排序号")
    private Integer orderNum;
}

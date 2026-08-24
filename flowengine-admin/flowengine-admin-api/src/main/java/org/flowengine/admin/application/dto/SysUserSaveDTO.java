package org.flowengine.admin.application.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.util.List;

/**
 * 用户保存/更新DTO
 */
@Data
@Schema(description = "用户保存/更新DTO")
public class SysUserSaveDTO implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @Schema(description = "用户ID用于更新")
    private Long userId;

    @NotBlank(message = "用户名称不能为空")
    @Size(min = 2, max = 20, message = "用户名称长度必须在2-20之间")
    @Schema(description = "用户名称")
    private String userName;

    @NotBlank(message = "用户昵称不能为空")
    @Size(min = 1, max = 30, message = "用户昵称长度必须在1-30之间")
    @Schema(description = "用户昵称")
    private String nickName;

    @Schema(description = "用户类型")
    private String userType;

    @Email(message = "邮箱格式不正确")
    @Schema(description = "邮箱地址")
    private String email;

    @Schema(description = "手机号码")
    private String phonenumber;

    @Schema(description = "用户性别:0-未知,1-男性,2-女性")
    private String sex;

    @Schema(description = "用户头像")
    private String avatar;

    @NotNull(message = "部门ID不能为空")
    @Schema(description = "所属部门ID")
    private Long deptId;

    @Schema(description = "所属公司ID")
    private Long companyId;

    @Schema(description = "工号")
    private String no;

    @Schema(description = "手机号")
    private String phone;

    @Schema(description = "部门负责人ID")
    private Long leaderId;

    @Schema(description = "身份证号")
    private String idCard;

    @Schema(description = "入职日期")
    private String entryDate;

    @Schema(description = "出生日期")
    private String birthday;

    @Schema(description = "籍贯")
    private String nativePlace;

    @Schema(description = "家庭住址")
    private String address;

    @Schema(description = "微信号")
    private String wechatId;

    @Schema(description = "QQ号")
    private String qqId;

    @Schema(description = "紧急联系人")
    private String emergencyContact;

    @Schema(description = "紧急联系电话")
    private String emergencyPhone;

    @Schema(description = "岗位ID")
    private Long postId;

    @Schema(description = "签名图片")
    private String signatureUrl;

    @Schema(description = "排序号")
    private Integer sortNum;

    @Schema(description = "状态:normal-正常,hidden-停用")
    private String status;

    @Schema(description = "角色ID列表")
    private List<Long> roleIds;

    @Schema(description = "备注信息")
    private String remark;

    @Schema(description = "用户密码(仅创建或修改密码时使用)")
    private String password;
}
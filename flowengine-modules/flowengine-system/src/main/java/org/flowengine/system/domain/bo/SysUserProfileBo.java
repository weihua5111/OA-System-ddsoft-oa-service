package org.flowengine.system.domain.bo;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.NoArgsConstructor;
import org.flowengine.common.core.constant.RegexConstants;
import org.flowengine.common.core.xss.Xss;
import org.flowengine.common.mybatis.core.domain.BaseEntity;

/**
 * 个人信息业务处理
 *
 * @author Michelle.Chung
 */

@Data
@NoArgsConstructor
@EqualsAndHashCode(callSuper = true)
public class SysUserProfileBo extends BaseEntity {

    /**
     * 用户昵称
     */
    @Xss(message = "用户昵称不能包含脚本字符")
    @Size(min = 0, max = 30, message = "用户昵称长度不能超过{max}个字符")
    private String nickName;

    /**
     * 用户邮箱
     */
    @Email(message = "邮箱格式不正确")
    @Size(min = 0, max = 50, message = "邮箱长度不能超过{max}个字符")
    private String email;

    /**
     * 手机号码
     */
    @Pattern(regexp = RegexConstants.MOBILE, message = "手机号格式不正确")
    private String phonenumber;

    /**
     * 用户性别（0男 1女 2未知）
     */
    private String sex;

    /**
     * 用户地址
     * 20261028-兼容层拆除后补：appfa 个人资料需保存地址（sys_user.address 原生已有字段，此处放开更新）
     */
    @Size(min = 0, max = 255, message = "地址长度不能超过{max}个字符")
    private String address;

    /**
     * 微信号
     * 20261028-兼容层拆除后补：appfa 个人资料需保存微信号（sys_user.wechat 原生已有字段，此处放开更新）
     */
    @Size(min = 0, max = 50, message = "微信号长度不能超过{max}个字符")
    private String wechat;

}

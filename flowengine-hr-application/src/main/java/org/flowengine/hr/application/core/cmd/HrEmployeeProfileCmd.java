package org.flowengine.hr.application.core.cmd;

import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;

/**
 * 员工基本资料修改入参（写路径转发 ISysUserService.updateUserProfile，不直接 UPDATE sys_user）。
 * 20261117-chenweihua：只开放 sys_user 原生可改字段；扩展表写端点 B0 不做（T6 生效服务再勘察）；
 * 账号/工号/部门/岗位/职级等主数据变更走系统管理域或单据生效联动，不在本 Cmd。
 * null 字段保持原值（updateUserProfile 对 phone/email/sex 是整列 SET，服务层先读后合并）。
 */
@Data
public class HrEmployeeProfileCmd implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /** 员工 sys_user.user_id（必填） */
    // 20261117-chenweihua B4-T4：@JsonProperty 对齐 core.ts HrEmployee 契约入参键 id/name/phone
    // （前端 profile.vue 以冻结 DTO 行 {...emp} 提交，键为 id/name/phone；反序列化映射到主数据列 userId/nickName/phonenumber）。
    @JsonProperty("id")
    private Long userId;

    /** 姓名（昵称） */
    @JsonProperty("name")
    private String nickName;

    /** 手机号 */
    @JsonProperty("phone")
    private String phonenumber;

    /** 邮箱 */
    private String email;

    /** 性别：0 男 / 1 女 / 2 未知 */
    private String sex;

    /** 地址（sys_user.address） */
    private String address;
}
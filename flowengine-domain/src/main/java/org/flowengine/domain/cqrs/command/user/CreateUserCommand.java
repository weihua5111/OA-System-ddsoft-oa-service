package org.flowengine.domain.cqrs.command.user;

import lombok.Data;
import lombok.experimental.Accessors;
import org.flowengine.domain.cqrs.command.ICommand;

/**
 * 创建用户命令
 *
 * @author 陈伟华
 * @since 2026-04-09
 */
@Data
@Accessors(chain = true)
public class CreateUserCommand implements ICommand {

    /** 命令ID（用于幂等校验） */
    private String commandId;

    /** 用户账号 */
    private String userName;

    /** 用户昵称 */
    private String nickName;

    /** 邮箱 */
    private String email;

    /** 手机号码 */
    private String phonenumber;

    /** 密码 */
    private String password;

    /** 租户ID */
    private Long tenantId;

    /** 部门ID */
    private Long deptId;

    /** 操作人ID */
    private Long operatorUserId;

    /** 性别 */
    private String sex;

    /** 角色ID列表 */
    private java.util.List<Long> roleIds;

    /** 备注 */
    private String remark;

    @Override
    public String getCommandId() {
        return commandId;
    }

    // ==================== 静态工厂方法 ====================

    /**
     * 创建用户命令
     */
    public static CreateUserCommand of(String userName, String nickName, String password,
                                       Long deptId, Long tenantId, String operatorUserId) {
        CreateUserCommand cmd = new CreateUserCommand();
        cmd.setUserName(userName);
        cmd.setNickName(nickName);
        cmd.setPassword(password);
        cmd.setDeptId(deptId);
        cmd.setTenantId(tenantId);
        if (operatorUserId != null) {
            cmd.setOperatorUserId(Long.valueOf(operatorUserId));
        }
        return cmd;
    }
}

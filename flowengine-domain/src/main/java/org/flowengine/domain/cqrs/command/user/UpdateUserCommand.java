package org.flowengine.domain.cqrs.command.user;

import lombok.Data;
import lombok.experimental.Accessors;
import org.flowengine.domain.cqrs.command.ICommand;

/**
 * 更新用户命令
 *
 * @author 陈伟华
 * @since 2026-04-09
 */
@Data
@Accessors(chain = true)
public class UpdateUserCommand implements ICommand {

    /** 命令ID（用于幂等校验） */
    private String commandId;

    /** 用户ID */
    private Long userId;

    /** 用户昵称 */
    private String nickName;

    /** 邮箱 */
    private String email;

    /** 手机号码 */
    private String phonenumber;

    /** 性别 */
    private String gender;

    /** 部门ID */
    private Long deptId;

    /** 操作人ID */
    private Long operatorUserId;

    /** 性别 */
    private String sex;

    /** 角色ID列表 */
    private java.util.List<Long> roleIds;

    /** 状态 */
    private String status;

    /** 备注 */
    private String remark;

    @Override
    public String getCommandId() {
        return commandId;
    }
}

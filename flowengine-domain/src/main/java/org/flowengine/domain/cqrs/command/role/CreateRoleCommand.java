package org.flowengine.domain.cqrs.command.role;

import lombok.Data;
import lombok.experimental.Accessors;
import org.flowengine.domain.cqrs.command.ICommand;

/**
 * 创建角色命令
 *
 * @author 陈伟华
 * @since 2026-04-09
 */
@Data
@Accessors(chain = true)
public class CreateRoleCommand implements ICommand {

    /** 命令ID（用于幂等校验） */
    private String commandId;

    /** 角色名称 */
    private String roleName;

    /** 角色权限字符 */
    private String roleKey;

    /** 显示顺序 */
    private Integer roleSort;

    /** 角色状态 */
    private String status;

    /** 租户ID */
    private Long tenantId;

    /** 操作人ID */
    private Long operatorUserId;

    /** 备注 */
    private String remark;

    @Override
    public String getCommandId() {
        return commandId;
    }
}

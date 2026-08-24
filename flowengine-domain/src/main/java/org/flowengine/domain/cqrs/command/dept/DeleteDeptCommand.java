package org.flowengine.domain.cqrs.command.dept;

import lombok.Data;
import lombok.experimental.Accessors;
import org.flowengine.domain.cqrs.command.ICommand;

/**
 * 删除部门命令
 *
 * @author 陈伟华
 * @since 2026-04-09
 */
@Data
@Accessors(chain = true)
public class DeleteDeptCommand implements ICommand {

    /** 命令ID（用于幂等校验） */
    private String commandId;

    /** 部门ID */
    private Long deptId;

    /** 操作人ID */
    private Long operatorUserId;

    @Override
    public String getCommandId() {
        return commandId;
    }
}

package org.flowengine.domain.cqrs.command.user;

import lombok.Data;
import lombok.experimental.Accessors;
import org.flowengine.domain.cqrs.command.ICommand;

/**
 * 删除用户命令
 *
 * @author 陈伟华
 * @since 2026-04-09
 */
@Data
@Accessors(chain = true)
public class DeleteUserCommand implements ICommand {

    /** 命令ID（用于幂等校验） */
    private String commandId;

    /** 用户ID */
    private Long userId;

    /** 操作人ID */
    private Long operatorUserId;

    @Override
    public String getCommandId() {
        return commandId;
    }

    // ==================== 静态工厂方法 ====================

    /**
     * 创建删除用户命令
     */
    public static DeleteUserCommand of(Long userId, String operatorUserId) {
        DeleteUserCommand cmd = new DeleteUserCommand();
        cmd.setUserId(userId);
        if (operatorUserId != null) {
            cmd.setOperatorUserId(Long.valueOf(operatorUserId));
        }
        return cmd;
    }
}

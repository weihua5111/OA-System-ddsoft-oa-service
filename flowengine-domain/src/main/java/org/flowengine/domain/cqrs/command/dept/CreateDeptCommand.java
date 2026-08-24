package org.flowengine.domain.cqrs.command.dept;

import lombok.Data;
import lombok.experimental.Accessors;
import org.flowengine.domain.cqrs.command.ICommand;

/**
 * 创建部门命令
 *
 * @author 陈伟华
 * @since 2026-04-09
 */
@Data
@Accessors(chain = true)
public class CreateDeptCommand implements ICommand {

    /** 命令ID（用于幂等校验） */
    private String commandId;

    /** 父部门ID */
    private Long parentId;

    /** 部门名称 */
    private String deptName;

    /** 显示顺序 */
    private Integer deptSort;

    /** 负责人 */
    private String leader;

    /** 联系电话 */
    private String phone;

    /** 邮箱 */
    private String email;

    /** 部门状态 */
    private String status;

    /** 租户ID */
    private Long tenantId;

    /** 操作人ID */
    private Long operatorUserId;

    @Override
    public String getCommandId() {
        return commandId;
    }
}

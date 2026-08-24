package org.flowengine.workflow.infrastructure.sys.persistence;

import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

/**
 * 与 RuoYi sys_user_role 对齐的最小字段。
 */
@Data
@TableName("sys_user_role")
public class SysRolePO {

    @TableId("user_id")
    private Long userId;

    private Long roleId;
}

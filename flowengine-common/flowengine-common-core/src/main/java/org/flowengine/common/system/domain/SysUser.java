package org.flowengine.common.system.domain;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.io.Serializable;

/**
 * 用户 PO（flowengine-common-core 持久化对象）
 * <p>
 * 用于 flowengine-app-admin 的 SysUserMapper。
 * 实际数据由 flowengine-system 提供。
 *
 * @author 陈伟华
 */
@Data
@TableName("sys_user")
public class SysUser implements Serializable {

    private static final long serialVersionUID = 1L;

    @TableId(type = IdType.AUTO)
    private Long userId;

    private String userName;

    private String nickName;

    private String delFlag;
}

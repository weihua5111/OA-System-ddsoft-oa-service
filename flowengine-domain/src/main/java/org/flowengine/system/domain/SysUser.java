package org.flowengine.system.domain;

import lombok.Data;
import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 用户领域模型（flowengine-domain 桩实现）
 * <p>
 * 用于兼容旧 Controller，真实数据由 ruoyi-system 通过适配器提供。
 *
 * @author 陈伟华
 */
@Data
public class SysUser implements Serializable {

    private static final long serialVersionUID = 1L;

    private Long userId;

    private Long deptId;

    private String userName;

    private String nickName;

    private String email;

    private String phonenumber;

    private String avatar;

    private String remark;

    private String status;

    private String delFlag;

    private String createBy;

    private LocalDateTime createTime;

    private String updateBy;

    private LocalDateTime updateTime;
}

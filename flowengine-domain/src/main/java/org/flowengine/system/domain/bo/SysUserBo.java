package org.flowengine.system.domain.bo;

import lombok.Data;
import java.io.Serializable;

/**
 * 用户查询对象（flowengine-domain BO）
 *
 * @author 陈伟华
 */
@Data
public class SysUserBo implements Serializable {

    private static final long serialVersionUID = 1L;

    private Long userId;

    private Long deptId;

    private String userName;

    private String nickName;

    private String status;

    private String phonenumber;

    private String email;
}

package org.flowengine.admin.application.business.dto;

import lombok.Data;
import lombok.experimental.Accessors;

import java.io.Serial;
import java.io.Serializable;

/**
 * 用户引用DTO
 * 用于考勤配置中引用用户信息
 *
 * @author 陈伟华
 */
@Data
@Accessors(chain = true)
public class UserRefDTO implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /**
     * 用户ID
     */
    private Long userId;

    /**
     * 用户名称
     */
    private String userName;

    /**
     * 用户头像
     */
    private String avatar;
}

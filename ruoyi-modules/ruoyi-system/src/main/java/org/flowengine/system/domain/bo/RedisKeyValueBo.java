package org.flowengine.system.domain.bo;

import jakarta.validation.constraints.NotBlank;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;

/**
 * Redis 键值操作 BO
 *
 * @author 陈伟华
 */
@Data
public class RedisKeyValueBo implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /** 键名 */
    @NotBlank(message = "键名不能为空")
    private String key;

    /** 值 */
    private String value;

    /** 过期时间（秒，-1 表示永不过期） */
    private Long expire;
}

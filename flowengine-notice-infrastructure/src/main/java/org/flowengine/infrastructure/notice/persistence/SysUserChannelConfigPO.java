package org.flowengine.infrastructure.notice.persistence;

import com.baomidou.mybatisplus.annotation.TableName;
import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;
import lombok.Data;
import lombok.experimental.Accessors;

/** system_user_config 持久化对象（M4 notice 批：表映射注解只允许出现在基础设施侧，列集与纯化前实体逐字一致）。 */
@Data
@Accessors(chain = true)
@TableName("system_user_config")
public class SysUserChannelConfigPO implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    private Long id;
    /** 用户 ID */
    private Long userId;
    /** 配置类型；渠道开关固定为 notification */
    private String configType;
    /** 配置内容（JSON 字符串） */
    private String configContent;
    private LocalDateTime createTime;
    private LocalDateTime updateTime;
    private String tenantId;
}

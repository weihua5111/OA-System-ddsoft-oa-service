package org.flowengine.system.domain;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;

/** 外部身份与内部用户的映射及解绑留痕。 */
@Data
@TableName("sys_d9_identity_link")
public class SysD9IdentityLink implements Serializable {
    @Serial
    private static final long serialVersionUID = 1L;

    @TableId(value = "id", type = IdType.AUTO)
    private Long id;
    private String tenantId;
    private String provider;
    private String externalId;
    private Long userId;
    private String status;
    private Long boundBy;
    private LocalDateTime boundAt;
    private LocalDateTime unboundAt;
    private String requestKey;
}

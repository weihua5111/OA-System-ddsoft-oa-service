package org.flowengine.system.domain;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;

/** 一次性验证码挑战：仅保存摘要与失败次数，不保存明文验证码。 */
@Data
@TableName("sys_d9_login_challenge")
public class SysD9LoginChallenge implements Serializable {
    @Serial
    private static final long serialVersionUID = 1L;

    @TableId(value = "id", type = IdType.AUTO)
    private Long id;
    private String tenantId;
    private String provider;
    private String target;
    private String challengeId;
    private String codeHash;
    private LocalDateTime expiresAt;
    private LocalDateTime consumedAt;
    private Integer attempts;
    private LocalDateTime createdAt;
}

package org.flowengine.app.web.domain.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;

/**
 * 锁屏视图对象
 * <p>安全约束：本对象刻意不含 passwordHash / failCount 等凭据与风控字段，
 * GET /get 仅返回 isLock 与是否已设密码。</p>
 */
@Data
@Schema(description = "锁屏视图对象")
public class EcUserLockVo implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @Schema(description = "当前是否处于锁屏状态")
    private Boolean isLock;

    @Schema(description = "是否已设置锁屏密码")
    private Boolean hasPassword;
}

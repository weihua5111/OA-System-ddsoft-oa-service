package org.flowengine.app.web.domain.bo;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;
import lombok.EqualsAndHashCode;
import org.flowengine.common.mybatis.core.domain.BaseEntity;

import java.io.Serial;

/**
 * 锁屏业务对象
 * <p>password 只在 set-password/verify 入参出现，服务层立即哈希/比对，绝不入库或回显。</p>
 */
@Data
@EqualsAndHashCode(callSuper = true)
@JsonIgnoreProperties(ignoreUnknown = true)
@Schema(description = "锁屏业务对象")
public class EcUserLockBo extends BaseEntity {

    @Serial
    private static final long serialVersionUID = 1L;

    @Schema(description = "锁屏密码明文（仅传输，服务端哈希后存储）")
    private String password;

    @Schema(description = "锁屏状态")
    private Boolean isLock;
}

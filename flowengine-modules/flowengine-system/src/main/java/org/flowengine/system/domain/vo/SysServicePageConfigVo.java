package org.flowengine.system.domain.vo;

import io.github.linpeilie.annotations.AutoMapper;
import lombok.Data;
import lombok.EqualsAndHashCode;
import org.flowengine.system.domain.SysServicePageConfig;

import java.io.Serial;

/**
 * 服务页配置 VO。
 */
@Data
@EqualsAndHashCode(callSuper = true)
@AutoMapper(target = SysServicePageConfig.class)
public class SysServicePageConfigVo extends SysServicePageConfig {

    @Serial
    private static final long serialVersionUID = 1L;
}

package org.flowengine.system.domain.vo;

import lombok.Data;
import lombok.EqualsAndHashCode;
import org.flowengine.system.domain.SysDesignProject;

import java.io.Serial;

/**
 * AI 设计项目 VO
 *
 * @author 陈伟华
 */
@Data
@EqualsAndHashCode(callSuper = false)
public class SysDesignProjectVo extends SysDesignProject {

    @Serial
    private static final long serialVersionUID = 1L;
}
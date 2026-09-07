package org.flowengine.system.domain.bo;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;
import lombok.EqualsAndHashCode;
import org.flowengine.system.domain.SysDesignProject;

import java.io.Serial;

/**
 * AI 设计项目 BO
 *
 * @author 陈伟华
 */
@Data
@EqualsAndHashCode(callSuper = false)
public class SysDesignProjectBo extends SysDesignProject {

    @Serial
    private static final long serialVersionUID = 1L;

    /** 项目名称（必填） */
    @NotBlank(message = "项目名称不能为空")
    @Size(max = 100, message = "项目名称长度不能超过100个字符")
    private String name;

    /** 项目说明 */
    @Size(max = 500, message = "项目说明长度不能超过500个字符")
    private String description;
}
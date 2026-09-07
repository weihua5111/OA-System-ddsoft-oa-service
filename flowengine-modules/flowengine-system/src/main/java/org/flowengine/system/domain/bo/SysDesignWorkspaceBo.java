package org.flowengine.system.domain.bo;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;
import lombok.EqualsAndHashCode;
import org.flowengine.system.domain.SysDesignWorkspace;

import java.io.Serial;

/**
 * 设计工作空间 BO
 *
 * @author 陈伟华
 */
@Data
public class SysDesignWorkspaceBo extends SysDesignWorkspace {

    @Serial
    private static final long serialVersionUID = 1L;

    @NotBlank(message = "工作空间名称不能为空")
    @Size(max = 100, message = "工作空间名称长度不能超过100个字符")
    private String name;

    @Size(max = 500, message = "描述长度不能超过500个字符")
    private String description;

    private String settings;

    private String globalSettings;

    private String userPreferences;

    private String extraJson;
}
package org.flowengine.system.domain.bo;

import jakarta.validation.constraints.NotBlank;
import lombok.Data;
import lombok.EqualsAndHashCode;
import org.flowengine.system.domain.SysDesignPageVersion;

import java.io.Serial;

/**
 * 设计页面版本 BO
 *
 * @author 陈伟华
 */
@Data
public class SysDesignPageVersionBo extends SysDesignPageVersion {

    @Serial
    private static final long serialVersionUID = 1L;

    @NotBlank(message = "页面ID不能为空")
    private String pageId;

    @NotBlank(message = "版本号不能为空")
    private String version;

    private String label;

    private String payload;

    private String source;

    private String data;

    private String snapshot;
}
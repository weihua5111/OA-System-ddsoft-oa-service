package org.flowengine.system.domain.bo;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;
import lombok.EqualsAndHashCode;
import org.flowengine.system.domain.SysDesignPage;

import java.io.Serial;
import java.math.BigDecimal;

/**
 * 设计页面 BO
 *
 * @author 陈伟华
 */
@Data
@EqualsAndHashCode(callSuper = false)
public class SysDesignPageBo extends SysDesignPage {

    @Serial
    private static final long serialVersionUID = 1L;

    @NotBlank(message = "页面名称不能为空")
    @Size(max = 100, message = "页面名称长度不能超过100个字符")
    private String name;

    @Size(max = 500, message = "描述长度不能超过500个字符")
    private String description;

    private String data;

    private String preview;

    private String category;

    private String extraJson;

    private Integer sort;

    private String status;

    private Integer width;

    private Integer height;

    private BigDecimal zoom;

    private Integer clip;

    private String objects;

    private String backgroundImage;

    private String parentId;
}
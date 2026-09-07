package org.flowengine.system.domain.bo;

import jakarta.validation.constraints.NotBlank;
import lombok.Data;
import lombok.EqualsAndHashCode;
import org.flowengine.system.domain.SysDesignTemplateCollect;

import java.io.Serial;

/**
 * 设计模板收藏 BO
 *
 * @author 陈伟华
 */
@Data
@EqualsAndHashCode(callSuper = false)
public class SysDesignTemplateCollectBo extends SysDesignTemplateCollect {

    @Serial
    private static final long serialVersionUID = 1L;

    @NotBlank(message = "模板ID不能为空")
    private String templateId;

    private Boolean collected;

    /**
     * 是否为切换模式（true: 切换收藏状态, false: 设置为指定状态）
     */
    private Boolean toggleMode;
}
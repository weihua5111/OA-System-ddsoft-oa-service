package org.flowengine.app.web.domain.bo;

import lombok.Data;

import jakarta.validation.constraints.NotNull;
import java.io.Serializable;

/**
 * 快捷应用BO
 * 20260515-陈伟华-快捷应用业务对象
 *
 * @author 陈伟华
 * @date 2026-05-15
 */
@Data
public class NewtabQuickAppBo implements Serializable {

    private static final long serialVersionUID = 1L;

    /**
     * 主键ID
     */
    private Long id;

    /**
     * 应用ID
     */
    @NotNull(message = "应用ID不能为空")
    private Long appId;

    /**
     * 排序号
     */
    private Integer sortNo;

    /**
     * 来源:pc/mobile
     */
    private String source;
}

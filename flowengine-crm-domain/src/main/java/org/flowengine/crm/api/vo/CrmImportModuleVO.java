package org.flowengine.crm.api.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;

/**
 * 批量导入模块清单项（BP-06）。
 *
 * <p>20261102-chenweihua：前端要靠这份清单决定「导入」按钮**给不给点**，
 * 所以清单里必须同时给出「模块中文名」——
 * 只有英文标识的话，提示会变成「opportunity 的批量导入尚未接入」，
 * 用户根本不知道说的是哪个页面。
 */
@Data
@Schema(description = "批量导入模块清单项")
public class CrmImportModuleVO implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /** 模块标识（与列表页的 module 一致） */
    @Schema(description = "模块标识")
    private String module;

    /** 模块中文名 */
    @Schema(description = "模块名称")
    private String moduleName;

    /** 是否已接入批量导入 */
    @Schema(description = "是否已接入")
    private Boolean supported;
}

package org.flowengine.crm.api.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.util.List;

/**
 * 导入模板描述（BP-06）。
 *
 * <p>20261102-chenweihua：前端向导第 1 步要展示「表头说明」，
 * 第 1 步的「下载模板」按钮也要按这份描述生成文件。
 * 两处共用一份描述 ⇒ 前端不会出现「下载的模板和预览表格列对不上」。
 */
@Data
@Schema(description = "导入模板描述")
public class CrmImportTemplateVO implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /** 模板键（= 模块标识） */
    @Schema(description = "模板键")
    private String templateKey;

    /** 模板名称 */
    @Schema(description = "模板名称")
    private String templateName;

    /** 模块中文名 */
    @Schema(description = "模块名称")
    private String moduleName;

    /** 表头列表（顺序即模板顺序） */
    @Schema(description = "模板表头")
    private List<String> headers;

    /** 列定义 [{header, field, required}] */
    @Schema(description = "列定义")
    private List<CrmImportColumnVO> columns;

    /** 表头 → 业务字段的映射 */
    @Schema(description = "表头与业务字段的映射")
    private java.util.Map<String, String> mapping;

    /**
     * 本模块的导入规则提示（前端向导的「特别提示」区直接显示）。
     *
     * <p>20261102-chenweihua：判重口径每个模块不一样（客户按名称、联系人按手机号），
     * 提示由后端给，前端不按模块硬编码。
     */
    @Schema(description = "导入规则提示")
    private List<String> tips;
}

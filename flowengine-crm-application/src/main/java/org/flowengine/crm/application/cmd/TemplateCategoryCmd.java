package org.flowengine.crm.application.cmd;

import lombok.Data;

import java.io.Serial;
import java.io.Serializable;

/**
 * 模板分类新增 / 修改入参（BP-07）。
 *
 * <p>20261102-chenweihua：原型《分类管理》表单只有三列 ——
 * 分类名称（必填）/ 备注信息（0/300）/ 启用分类（开关）。
 */
@Data
public class TemplateCategoryCmd implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /** 主键（修改时必填） */
    private Long id;

    /** 分类名称 */
    private String categoryName;

    /** 分类类型：sms / email；不传时按短信处理 */
    private String categoryType;

    /** 是否启用：1 启用 / 0 停用；不传时默认启用 */
    private String enabled;

    /** 备注 */
    private String remark;

    /** 排序号 */
    private Integer sortOrder;
}

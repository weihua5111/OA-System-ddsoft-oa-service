package org.flowengine.crm.api.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;

/**
 * 通用报表的列定义。
 *
 * <p>20261030-chenweihua：key 与 title 必须与前端定义表逐字一致，
 * 前端表格按 key 取值渲染，对不上就是整列空白。
 */
@Data
@Schema(description = "通用报表列")
public class CrmReportColumnVO implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /** 列字段 key */
    @Schema(description = "列字段 key")
    private String key;

    /** 列标题 */
    @Schema(description = "列标题")
    private String title;

    /** 是否数值列 */
    @Schema(description = "是否数值列")
    private Boolean numeric;
}

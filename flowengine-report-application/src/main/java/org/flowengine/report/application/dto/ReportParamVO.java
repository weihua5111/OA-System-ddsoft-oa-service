package org.flowengine.report.application.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

/**
 * 报表参数 VO
 *
 * @author 陈伟华
 * @since 2026-04-17
 */
@Data
@Schema(description = "报表参数定义")
public class ReportParamVO {

    @Schema(description = "参数名称")
    private String name;

    @Schema(description = "参数标题")
    private String title;

    @Schema(description = "参数类型: STRING, NUMBER, DATE, DATETIME, SELECT, MULTI_SELECT")
    private String type;

    @Schema(description = "默认值")
    private Object defaultValue;

    @Schema(description = "是否必填")
    private Boolean required;

    @Schema(description = "可选值列表 (SELECT类型)")
    private java.util.List<Object> options;

    @Schema(description = "数据源 (动态选项)")
    private String dataSource;

    @Schema(description = "placeholder")
    private String placeholder;
}
package org.flowengine.workflow.application.workflow.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.io.Serializable;
import java.util.List;

/**
 * 导出流程数据请求DTO
 * 兼容oa-jees…系统: com.jeespring.modules.workFlowInst.param.SaveWorkFlowInstParam
 */
@Data
@Schema(description = "导出流程数据请求")
public class ExportFlowDataDTO implements Serializable {

    private static final long serialVersionUID = 1L;

    /** 流程ID或procId */
    @Schema(description = "流程ID或procId")
    private String flowId;

    /** 表单ID */
    @Schema(description = "表单ID")
    private String formId;

    /** 表单版本 */
    @Schema(description = "表单版本")
    private String formVersion;

    /** 开始日期 */
    @Schema(description = "开始日期")
    private String startDate;

    /** 结束日期 */
    @Schema(description = "结束日期")
    private String endDate;

    /** 导出文件地址 */
    @Schema(description = "导出文件地址")
    private String excelTotalAddress;

    /** 流程实例ID列表 */
    @Schema(description = "流程实例ID列表")
    private List<String> instIds;

    /** 流程名称 */
    @Schema(description = "流程名称")
    private String flowName;

    /** 流程分类名称 */
    @Schema(description = "流程分类名称")
    private String flowCateName;

    /** 流程定义key */
    @Schema(description = "流程定义key")
    private String procDefKey;

    /** 版本号 */
    @Schema(description = "版本号")
    private String version;
}

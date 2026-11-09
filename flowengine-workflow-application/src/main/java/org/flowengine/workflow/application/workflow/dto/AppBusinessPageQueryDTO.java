package org.flowengine.workflow.application.workflow.dto;

import lombok.Data;

import java.util.List;
import java.util.Map;

/**
 * 应用配置「预览业务表格」查询参数
 *
 * <p>2026-11-09 chenweihua：
 * 预览表格的数据源是本流程的流程实例（fe_wf_inst_info）＋ 目标步骤对应的动态表单物理表
 * （fe_frm_{formKey}_v{version}）。前端把当前应用配置（未保存也可预览）一并带上来，
 * 服务端据此决定取哪张物理表、展示哪些字段、哪些字段做搜索/合计/动态数据。
 * 所有涉及表名/列名的值都在服务端做白名单校验，不直接拼接未校验的字符串。</p>
 */
@Data
public class AppBusinessPageQueryDTO {

    /** 页码，从 1 开始（默认 1） */
    private Integer pageNum = 1;

    /** 每页条数（默认 10，服务端上限 100） */
    private Integer pageSize = 10;

    /** 流程标题关键字（模糊匹配 fe_wf_inst_info.name） */
    private String title;

    /** 新建人：fe_wf_inst_info.starter 原始值（精确匹配） */
    private String starter;

    /** 新建时间起（yyyy-MM-dd，含当天） */
    private String startDateFrom;

    /** 新建时间止（yyyy-MM-dd，含当天） */
    private String startDateTo;

    /** 业务分类（精确匹配 fe_wf_inst_info.business_type） */
    private String businessType;

    /** 当前步骤名称（精确匹配 fe_wf_inst_info.current_step_name） */
    private String currentStepName;

    /** 表单字段搜索：fieldId -> 关键字（模糊匹配表单物理表对应列） */
    private Map<String, String> fieldFilters;

    /**
     * 表单标识。应用配置里存的是「formId.formVersion」，
     * 例如 "2.1" 或 "share_Activity_1t4e43w_2.1"。
     */
    private String formId;

    /** 表单版本号（从 formId 里解析失败时兜底用） */
    private Integer formVersion;

    /** 取数步骤 ID（动态表单物理表的 step_id 列） */
    private String stepId;

    /**
     * 步骤筛选（业务表格顶部步骤条点击的值）：
     * 为空或 "null" 表示全部；"finish" 表示已办结（status = 3）；
     * 其它值按 fe_wf_inst_info.current_step_id 精确匹配。
     */
    private String stepKey;

    /**
     * 步骤条上展示的步骤 ID 列表（应用配置勾选项，不含 null / finish）。
     * 传入时只返回这些步骤的实例数，避免把库里其它步骤的计数一并下发。
     */
    private List<String> stepKeys;

    /** 表格列配置（仅传需要的字段，未传则表格只有固定列） */
    private List<ColumnDef> columns;

    /**
     * 表单字段列配置
     */
    @Data
    public static class ColumnDef {
        /** 字段 ID（对应物理表列 f_{fieldId}） */
        private String fieldId;
        /** 字段默认名称（列名兜底） */
        private String fieldName;
        /** 自定义列名（优先于 fieldName） */
        private String customName;
        /** 是否展示为表格列 */
        private Boolean show;
        /** 是否作为搜索项 */
        private Boolean searchable;
        /** 是否计算列（表格底部合计） */
        private Boolean computed;
        /** 计算类型：sum / avg */
        private String computeType;
        /** 是否动态数据卡片 */
        private Boolean dynamic;
        /** 动态数据自定义名称 */
        private String dynamicName;
        /** 动态数据统计方式：sum / avg / count */
        private String statType;
    }
}

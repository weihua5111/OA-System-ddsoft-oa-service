package org.flowengine.workflow.application.definition.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

/**
 * 流程「使用帮助（办事指南）」配置传输对象，同时用作保存入参与读取出参。
 *
 * 依赖：无
 * 被依赖：FlowHallConfigController、FlowHallConfigApplicationService
 * 约束：字段必须与前端 hall-config/config.ts 的 ConfigState 一一对应
 *
 * 20261104-chenweihua
 *
 * 入参与出参共用一个类：这份配置本来就是「前端整份提交、前端整份取回」，
 * 拆成 SaveRequest + DTO 两组同名字段只会多出几十行无差异的映射。
 *
 * 数组/对象型字段用 Map 而不是强类型值对象：后端只做整体存取，
 * 结构由前端单方面演进；强类型会把前端新增的键当未知属性丢掉。
 *
 * 不提供 id / 审计字段：前端按 definitionId 定位配置，拿主键没有用处，
 * 而 19 位雪花 ID 一旦进 JSON 数字，JavaScript 的 Number 精度不足会直接读错。
 */
@Data
@Schema(description = "流程使用帮助配置")
public class FlowHallConfigDTO {

    @Schema(description = "流程定义ID", requiredMode = Schema.RequiredMode.REQUIRED)
    private String definitionId;

    @Schema(description = "事项标题")
    private String title;

    @Schema(description = "标签文案数组")
    private List<String> tags;

    @Schema(description = "头部键值项数组：key/label/value/color/required")
    private List<Map<String, Object>> metaFields;

    @Schema(description = "综合评分 0-10")
    private BigDecimal score;

    @Schema(description = "评分说明文案")
    private String scoreLabel;

    @Schema(description = "锚点导航数组：key/label/blockTitle/enabled")
    private List<Map<String, Object>> tabs;

    @Schema(description = "基本情况富文本 HTML；可含 Tiptap 输出的 span 内联字号/文字颜色样式")
    private String basicInfo;

    @Schema(description = "办理流程步骤数组：id/index/name/desc")
    private List<Map<String, Object>> processSteps;

    @Schema(description = "申请材料区块标题")
    private String materialsTitle;

    @Schema(description = "申请材料表头文案：index/name/type/copies/necessity/action")
    private Map<String, Object> materialHeaders;

    @Schema(description = "申请材料行数组：id/name/type/copies/necessity/attachment")
    private List<Map<String, Object>> materials;

    @Schema(description = "受理条件区块标题")
    private String conditionsTitle;

    @Schema(description = "是否同时显示办理条件与办理材料")
    private Boolean conditionsEnabled;

    @Schema(description = "受理条件条目数组：id/text")
    private List<Map<String, Object>> conditions;

    @Schema(description = "收费区块标题")
    private String feeTitle;

    @Schema(description = "收费条目数组：id/text")
    private List<Map<String, Object>> fees;

    @Schema(description = "设定依据区块标题")
    private String basisTitle;

    @Schema(description = "设定依据数组：id/name/linkType/attachment/url")
    private List<Map<String, Object>> basisRows;

    @Schema(description = "办理地点区块标题")
    private String locationTitle;

    @Schema(description = "办理地点数组：id/text")
    private List<Map<String, Object>> locations;

    @Schema(description = "常见问题数组：id/q/a")
    private List<Map<String, Object>> faqs;

    @Schema(description = "底部按钮配置：fav/share/consult/viewGuide/apply 每项含 label；enabled 控制底部按钮是否显示，helpEnabled 控制是否启用使用帮助引导")
    private Map<String, Object> footerButtons;

    @Schema(description = "咨询按钮绑定的用户ID，空串表示未绑定")
    private String consultUserId;

    @Schema(description = "咨询按钮绑定的用户姓名")
    private String consultUserName;
}

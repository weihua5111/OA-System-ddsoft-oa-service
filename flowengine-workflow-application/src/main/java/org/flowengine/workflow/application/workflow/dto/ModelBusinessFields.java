package org.flowengine.workflow.application.workflow.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.math.BigDecimal;

/**
 * 流程模型「业务表单字段」的唯一事实来源。
 * <p>
 * <b>为什么要有这个类</b>：新建/编辑业务表单的字段原先分散在
 * {@link ModelCreateDTO}、{@link ModelUpdateDTO} 两份 DTO 里，且 create/update
 * 两条写入路径各自手写一遍 {@code po.setXxx(dto.getXxx())}，回显路径
 * （{@code FlowModelApplicationService#convertToDTO}）再手写第三遍。
 * 新增一个表单字段要同时改 4 处，漏改任何一处都只是「静默少存一个字段」，
 * 不报错、不告警，线上才发现数据丢失。
 * <p>
 * <b>本类的约束</b>：这里只放「新建/编辑业务弹窗会提交的字段」。
 * modelKey / modelEditorJson / formJson / formType 属于模型本体字段，
 * 由 BPMN 编辑器等其它链路维护，<b>不允许</b>放进本类，避免表单保存把
 * BPMN XML 和表单配置冲掉。
 * <p>
 * 新增表单字段时：只在本类加一次字段，
 * create / update 由 {@code ModelBusinessFieldConverter} 自动映射，
 * 回显侧若未同步暴露到 {@code FlowModelDTO}，MapStruct 会
 * {@code unmappedTargetPolicy = ERROR} 直接编译失败。
 *
 * @author chenweihua
 * @since 2026-10-15
 */
@Data
@Schema(description = "流程模型业务表单字段（新建/编辑弹窗唯一事实来源）")
public class ModelBusinessFields {

    @Schema(description = "模型名称（前端 modelName）")
    private String modelName;

    /**
     * 分类ID，指向 fe_wf_category.id（bigint）。
     * <p>
     * 20261017-chenweihua：JSON 里以字符串下发（FlowModelDTO 上加了 ToStringSerializer），
     * 入参两种形态都收——Jackson 对数字串到 Long 的强制转换默认开启，
     * 前端保持传字符串即可，不要在前端做 Number() 转换：
     * fe_wf_category.id 存在 19 位雪花 ID，Number() 会截断末位。
     */
    @Schema(description = "分类ID（对应 fe_wf_category.id，bigint；建议以字符串传输）")
    private Long categoryId;

    @Schema(description = "描述/业务描述(富文本)")
    private String description;

    @Schema(description = "业务简介")
    private String introduce;

    @Schema(description = "封面图（相对路径，非 ossId）")
    private String cover;

    @Schema(description = "预览图（相对路径，逗号分隔，最多 3 张）")
    private String preview;

    @Schema(description = "图标（相对路径，非 ossId）")
    private String createImage;

    @Schema(description = "定价（元）")
    private BigDecimal pricing;

    @Schema(description = "定价时间: 0-永久, 1-每年")
    private String pricingTime;

    @Schema(description = "试用天数（null 表示不限）")
    private Integer canTry;

    @Schema(description = "外部使用: 0-否, 1-是")
    private Integer externalUse;

    @Schema(description = "市场分类")
    private String marketGroup;

    @Schema(description = "行业")
    private String industry;

    @Schema(description = "标签")
    private String type;

    @Schema(description = "上架市场: 0-否, 1-是")
    private String shelvesMarket;

    @Schema(description = "小编推荐: 0-否, 1-是")
    private String recommend;

    @Schema(description = "精品表单: 0-否, 1-是")
    private String boutique;

    @Schema(description = "行业精选: 0-否, 1-是")
    private String selectedMark;

    @Schema(description = "使用最多: 0-否, 1-是")
    private String useMost;

    @Schema(description = "最新上架: 0-否, 1-是")
    private String justIn;

    @Schema(description = "管理部门（部门ID，逗号分隔多选）")
    private String dept;
}

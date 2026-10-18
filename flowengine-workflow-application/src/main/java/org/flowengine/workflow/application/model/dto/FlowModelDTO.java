package org.flowengine.workflow.application.model.dto;

import com.fasterxml.jackson.databind.annotation.JsonSerialize;
import com.fasterxml.jackson.databind.ser.std.ToStringSerializer;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 流程模型DTO
 * <p>
 * 统一所有业务字段，与 fe_wf_model 表字段、WorkflowModelVO 完全对齐。
 * 此前 FlowModelDTO 缺少业务字段（introduce/cover/pricing 等），
 * 导致 FlowModelController 返回的数据不完整，编辑表单无法回显。
 */
@Data
@Schema(description = "流程模型DTO（统一完整字段）")
public class FlowModelDTO {

    // ========== 核心字段 ==========

    @Schema(description = "模型ID")
    private String id;

    @Schema(description = "模型名称")
    private String name;

    @Schema(description = "模型Key")
    private String key;

    @Schema(description = "模型描述")
    private String description;

    @Schema(description = "版本号")
    private Integer version;

    /**
     * 业务版本号（fe_wf_model.proc_version），与 Flowable act_re_procdef.version_ 同步。
     * 前端据此判断当前是第几个已部署版本。
     */
    @Schema(description = "业务版本号（fe_wf_model.proc_version）")
    private Integer procVersion;

    /**
     * BPMN XML 内容的 SHA-256 哈希。
     * 用于前端判断内容是否变化、是否需要发布。
     */
    @Schema(description = "BPMN XML 内容的标准化哈希（用于判断内容是否变化）")
    private String bpmnXmlHash;

    /**
     * 20260730-best practice：乐观锁版本号。
     * 每次 updateBpmnXmlWithRev 自动 +1。前端保存 BPMN 时必须带回这个值；
     * 后端校验失败 → 409 → 前端提示用户"已被他人修改"。
     */
    @Schema(description = "乐观锁版本号（BPMN 保存路径专用，每次保存后 +1）")
    private Integer rev;

    /**
     * 分类ID，指向 fe_wf_category.id。
     * <p>
     * 20261017-chenweihua：序列化成字符串而不是 JSON number。fe_wf_category.id 既有
     * 1/2/3/4 这种小值，也有 2065033820499853313 这种 19 位雪花 ID，超出 JS Number
     * 安全上限 2^53。序列化成 number 会被 axios 静默截断（2065033820499853313 →
     * 2065033820499853300），前端再原样回传就落到一个不存在的分类上，
     * 且全程不报错——正是 {@code FlowModelController} 类注释里为 fe_wf_model.id 记录过的同款坑。
     */
    @JsonSerialize(using = ToStringSerializer.class)
    @Schema(description = "分类ID（对应 fe_wf_category.id，bigint；JSON 中以字符串下发避免 JS 精度丢失）")
    private Long categoryId;

    @Schema(description = "分类名称")
    private String categoryName;

    @Schema(description = "BPMN编辑器JSON（Flowable格式，含childShapes/stencil等视图信息）")
    private String modelEditorJson;

    @Schema(description = "模型XML（BPMN 2.0标准格式，用于部署）")
    private String xml;

    @Schema(description = "SVG图形")
    private String svgXml;

    @Schema(description = "状态: draft-草稿, published-已发布")
    private String status;

    @Schema(description = "部署ID")
    private String deploymentId;

    @Schema(description = "创建人ID")
    private Long createBy;

    @Schema(description = "创建人名称")
    private String createByName;

    @Schema(description = "创建时间")
    private LocalDateTime createTime;

    @Schema(description = "更新时间")
    private LocalDateTime lastUpdateTime;

    /**
     * 20260730-best practice：协作状态指示器需要。
     * <p>
     * 前端进入编辑器时拉 fetchModelDetail 拿到这两个字段 →
     *   - "X 分钟前由 Y 修改"（显示给用户）
     *   - 比对当前用户 ID → 检测"最近 5 分钟内非本人修改" → 标红"可能并发"
     */
    @Schema(description = "最后更新人 ID")
    private Long updateBy;

    @Schema(description = "最后更新时间（用于协作状态计算）")
    private LocalDateTime updateTime;

    // ========== 业务信息 ==========

    @Schema(description = "业务简介")
    private String introduce;

    /**
     * 封面图 ossId（字符串）。
     * <p>
     * 注意：本字段在 DB 层存 ossId 数字字符串（如 "12345"），由 FlowModelController.enrichImageUrls
     * 在查询返回前转换为可访问的 URL（私有桶自动生成 120s 预签名）。
     * 前端上传成功后从 OSS 上传响应的 ossId 字段取值填入，保存时直接存 ossId。
     */
    @Schema(description = "封面图 ossId（查询时由后端自动转为可访问URL）")
    private String cover;

    /**
     * 预览图 ossId 列表（逗号分隔，如 "123,456,789"）。
     * <p>
     * 注意：DB 层存 ossId 数字字符串，FlowModelController.enrichImageUrls 在查询返回前批量转 URL。
     */
    @Schema(description = "预览图 ossId 列表（查询时由后端自动转为可访问URL，逗号分隔）")
    private String preview;

    /**
     * 图标 ossId（字符串）。
     * <p>
     * 同 cover 字段的转换逻辑。
     */
    @Schema(description = "图标 ossId（查询时由后端自动转为可访问URL）")
    private String createImage;

    @Schema(description = "定价（元）")
    private BigDecimal pricing;

    @Schema(description = "定价时间: 0-永久, 1-每年")
    private String pricingTime;

    @Schema(description = "试用天数（null表示无限）")
    private Integer canTry;

    @Schema(description = "外部使用: 0-否, 1-是")
    private Integer externalUse;

    // ========== 分类标签 ==========

    @Schema(description = "市场分类")
    private String marketGroup;

    @Schema(description = "行业")
    private String industry;

    @Schema(description = "标签")
    private String type;

    // ========== 市场配置 ==========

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

    // ========== 管理部门 ==========

    @Schema(description = "管理部门（多选逗号分隔的部门ID）")
    private String dept;
}

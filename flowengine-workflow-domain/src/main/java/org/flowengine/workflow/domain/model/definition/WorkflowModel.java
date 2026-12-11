package org.flowengine.workflow.domain.model.definition;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 流程模型领域模型，对应 fe_wf_model 表
 *
 * 开发时间：2026-09-04
 * 职责：封装流程模型的核心数据，不包含持久化细节
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class WorkflowModel {

    /** 主键ID */
    private Long id;

    /** 业务键 */
    private String modelKey;

    /** 模型名称 */
    private String modelName;

    /** 版本号 */
    private Integer version;

    /** 业务版本号，与 Flowable 引擎 act_re_procdef.version_ 同步 */
    private Integer procVersion;

    /** Flowable 部署主键（纯数字 Long） */
    private Long procDefinitionDbId;

    /** Flowable 部署主键（String 格式） */
    private String procDeploymentId;

    /** 上一版本的模型ID，用于版本链追溯 */
    private Long parentModelId;

    /** 是否最新版本（同一 modelKey 仅 1 行为 true） */
    private Boolean latestVersion;

    /** 是否设计草稿 */
    private Boolean isDraft;

    /** 乐观锁版本号 */
    private Integer rev;

    /** 分类业务ID，指向 fe_wf_category.id（bigint） */
    private Long categoryId;

    /** 描述 */
    private String description;

    /** BPMN 编辑器 JSON */
    private String modelEditorJson;

    /** BPMN 2.0 XML */
    private String bpmnXml;

    /** BPMN XML 的 SHA-256 哈希 */
    private String bpmnXmlHash;

    /** SVG 流程图 XML */
    private String modelSvgXml;

    /** 表单 JSON 配置 */
    private String formJson;

    /** 表单类型 */
    private String formType;

    /** 状态：draft-草稿, published-已发布 */
    private String status;

    /** 逻辑删除标志：0-正常, 1-已删除 */
    private Integer delFlag;

    /** 模型步骤 JSON */
    private String modelStepJson;

    /** 租户ID */
    private Long tenantId;

    /** 创建人 */
    private String createBy;

    /** 创建时间 */
    private LocalDateTime createTime;

    /** 更新人 */
    private String updateBy;

    /** 更新时间 */
    private LocalDateTime updateTime;

    /** 发布操作者 */
    private String publishedBy;

    /** 发布时间 */
    private LocalDateTime publishedTime;

    /** 备注 */
    private String remark;

    /** 简介 */
    private String introduce;

    /** 封面图 ossId */
    private String cover;

    /** 预览图 ossId 列表（逗号分隔） */
    private String preview;

    /** 图标 ossId */
    private String createImage;

    /** 定价 */
    private BigDecimal pricing;

    /** 定价时间 */
    private String pricingTime;

    /** 是否可试用 */
    private Integer canTry;

    /** 是否外部使用 */
    private Integer externalUse;

    /** 市场分组 */
    private String marketGroup;

    /** 行业 */
    private String industry;

    /** 类型 */
    private String type;

    /** 上架市场 */
    private String shelvesMarket;

    /** 推荐 */
    private String recommend;

    /** 精品 */
    private String boutique;

    /** 精选标记 */
    private String selectedMark;

    /** 最多使用 */
    private String useMost;

    /** 刚上架 */
    private String justIn;

    /** 部门 */
    private String dept;

    /** 自动编号起始值 */
    private Integer autoBeginNumber;

    /** 自动编号显示长度 */
    private Integer autoNumberLength;

    /** 自动工作名称表达式 */
    private String workNameExpression;

    /** 最大自动编号 */
    private Long maxNumber;
}

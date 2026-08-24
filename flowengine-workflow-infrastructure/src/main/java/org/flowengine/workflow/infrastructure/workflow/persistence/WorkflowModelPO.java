package org.flowengine.workflow.infrastructure.workflow.persistence;

import lombok.Data;
import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 流程模型持久化对象 - 对应 fe_wf_model 表
 */
@Data
@TableName("fe_wf_model")
public class WorkflowModelPO {

    @TableId(type = IdType.ASSIGN_ID)
    private Long id;

    @TableField("model_key")
    private String modelKey;

    @TableField("model_name")
    private String modelName;

    @TableField("version")
    private Integer version;

    /** 业务版本号：与 Flowable 引擎 act_re_procdef.version_ 同步递增（部署时取最新 procdef.version_+1） */
    @TableField("proc_version")
    private Integer procVersion;

    /** 当前 model 行对应的 Flowable 部署主键（act_re_deployment.id_，纯数字 Long） */
    @TableField("proc_definition_db_id")
    private Long procDefinitionDbId;

    /** 当前 model 行对应的 Flowable 部署主键（act_re_deployment.id_，String 格式） */
    @TableField("proc_deployment_id")
    private String procDeploymentId;

    /** 上一版本的 fe_wf_model.id，用于版本链追溯（首次部署为 NULL） */
    @TableField("parent_model_id")
    private Long parentModelId;

    /** 当前 model_key 是否最新版本（同一 model_key 仅 1 行为 TRUE） */
    @TableField("latest_version")
    private Boolean latestVersion;

    /**
     * 20260730-best practice：是否设计草稿
     *   TRUE  = 设计草稿（每个客户端、每个编辑会话一行；proc_version=NULL）
     *   FALSE = 已部署版本（每次部署一行；proc_version=1..N）
     * <p>
     * 关键：允许多客户端同时编辑同一 modelKey 互不冲突（多行草稿共存）。
     * 通过 partial unique index（见 V20260730）保证只有已部署行（is_draft=FALSE）的
     * proc_version 才全局唯一。
     */
    @TableField("is_draft")
    private Boolean isDraft;

    /**
     * 20260730-best practice：乐观锁版本号。
     * 每次 updateById 或显式 UPDATE 自动 +1。
     * <p>
     * 流程：
     *   1) 客户端打开编辑器 → 后端返回当前 row 包含 rev
     *   2) 客户端每次保存带 rev
     *   3) 服务端 update WHERE id=? AND rev=?，返回 rowCount
     *   4) rowCount=0 → 抛 409 Conflict → 客户端提示用户"已被他人修改，请刷新"
     * <p>
     * PG 用 SQL `SET rev = rev + 1`；MyBatis-Plus 的 @Version 注解在这里不适用
     * （字段非整型自增）。需要在 mapper 里手动写 "rev = rev + 1"。
     */
    @TableField("rev")
    private Integer rev;

    @TableField("category_id")
    private String categoryId;

    @TableField("description")
    private String description;

    @TableField("model_editor_json")
    private String modelEditorJson;

    @TableField("bpmn_xml")
    private String bpmnXml;

    /**
     * BPMN XML 内容的 SHA-256 哈希（不包含空白）。
     * 部署时比对哈希：相同则跳过部署、不递增 version，视为"无变化"。
     */
    @TableField("bpmn_xml_hash")
    private String bpmnXmlHash;

    @TableField("model_svg_xml")
    private String modelSvgXml;

    @TableField("form_json")
    private String formJson;

    @TableField("form_type")
    private String formType;

    @TableField("status")
    private String status;

    @TableField("del_flag")
    private Integer delFlag;

    @TableField("model_step_json")
    private String modelStepJson;

    @TableField("tenant_id")
    private Long tenantId;

    @TableField("create_by")
    private String createBy;

    @TableField("create_time")
    private LocalDateTime createTime;

    @TableField("update_by")
    private String updateBy;

    @TableField("update_time")
    private LocalDateTime updateTime;

    /** 发布操作者（v3.0 新增，发布快照时记录） */
    @TableField("published_by")
    private String publishedBy;

    /** 发布时间（v3.0 新增） */
    @TableField("published_time")
    private LocalDateTime publishedTime;

    @TableField("remark")
    private String remark;

    @TableField("introduce")
    private String introduce;

    /**
     * 封面图 ossId（字符串，关联 sys_oss.oss_id）。
     * <p>
     * 存储策略：存 ossId 数字字符串，FlowModelController 查询时通过 ISysOssService.selectUrlByIds
     * 转为可访问 URL（私有桶自动生成 120s 预签名 URL）。
     */
    @TableField("cover")
    private String cover;

    /**
     * 预览图 ossId 列表（逗号分隔，如 "123,456,789"）。
     * <p>
     * 存储策略：存 ossId 逗号分隔字符串，FlowModelController 查询时批量转 URL。
     */
    @TableField("preview")
    private String preview;

    /**
     * 图标 ossId（字符串，关联 sys_oss.oss_id）。
     * <p>
     * 存储策略：同 cover。
     */
    @TableField("create_image")
    private String createImage;

    @TableField("pricing")
    private BigDecimal pricing;

    @TableField("pricing_time")
    private String pricingTime;

    @TableField("can_try")
    private Integer canTry;

    @TableField("external_use")
    private Integer externalUse;

    @TableField("market_group")
    private String marketGroup;

    @TableField("industry")
    private String industry;

    @TableField("type")
    private String type;

    @TableField("shelves_market")
    private String shelvesMarket;

    @TableField("recommend")
    private String recommend;

    @TableField("boutique")
    private String boutique;

    @TableField("selected_mark")
    private String selectedMark;

    @TableField("use_most")
    private String useMost;

    @TableField("just_in")
    private String justIn;

    @TableField("dept")
    private String dept;

    @TableField("auto_begin_number")
    private Integer autoBeginNumber;

    @TableField("auto_number_length")
    private Integer autoNumberLength;

    @TableField("work_name_expression")
    private String workNameExpression;

    @TableField("max_number")
    private Long maxNumber;

    public String getKey() { return this.modelKey; }
    public void setKey(String key) { this.modelKey = key; }
    public String getCateid() { return this.categoryId; }
    public void setCateid(Long cateid) { this.categoryId = cateid == null ? null : String.valueOf(cateid); }
    public void setCateid(String cateid) { this.categoryId = cateid; }
    public String getModelId() { return this.id == null ? null : String.valueOf(this.id); }
    public void setModelId(String modelId) { /* no-op */ }
    public String getModelName() { return this.modelName; }
    public void setModelName(String modelName) { this.modelName = modelName; }
}

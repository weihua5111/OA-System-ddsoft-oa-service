package org.flowengine.workflow.infrastructure.workflow.persistence;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 流程模型持久化对象 - 对应 fe_wf_model 表
 *
 * 表结构（PostgreSQL \d fe_wf_model 实测）：
 *   id                   bigint          PK
 *   model_key            varchar(64)        -- 业务键
 *   model_name           varchar(256)       -- 名称
 *   version              int
 *   category_id          varchar(64)        -- 分类业务ID（字符串）
 *   description          varchar(1024)
 *   model_editor_json    text
 *   model_svg_xml        text
 *   form_json            text
 *   create_by            varchar(64)
 *   create_time          timestamp
 *   update_by            varchar(64)
 *   update_time          timestamp
 *   del_flag             int                -- 0-正常, 1-已删除
 *   status               varchar(32)       -- 'draft'-草稿, 'published'-已发布
 *
 * 字段命名约定：Java 字段名与表列名一一对应，驼峰转下划线由 @TableField 显式声明，
 * 避免依赖 MyBatis-Plus 的全局 mapUnderscoreToCamelCase 规则。
 *
 * 兼容方法：getKey/setKey/getCateid/setCateid/getModelId/setModelId 是为历史
 * service 留的兼容 API，调用方无需修改。
 */
@Data
@TableName("fe_wf_model")
public class ModelPO {

    @TableId(type = IdType.ASSIGN_ID)
    private Long id;

    /** 业务键 */
    @TableField("model_key")
    private String modelKey;

    /** 名称 */
    @TableField("model_name")
    private String name;

    /** 流程版本 */
    @TableField("version")
    private Integer version;

    /** 分类业务ID（字符串） */
    @TableField("category_id")
    private String categoryId;

    /** 描述 */
    @TableField("description")
    private String description;

    /** 自动编号计数器 */
    @TableField("auto_begin_number")
    private Integer autoBeginNumber;

    /** 自动编号显示长度 */
    @TableField("auto_number_length")
    private Integer autoNumberLength;

    /** 自动工作名称表达式 */
    @TableField("work_name_expression")
    private String workNameExpression;

    /** 最大自动编号 */
    @TableField("max_number")
    private Integer maxNumber;

    /** 创建人 */
    @TableField("create_by")
    private String creator;

    /** 创建时间 */
    @TableField("create_time")
    private LocalDateTime creatime;

    /** BPMN编辑器JSON */
    @TableField("model_editor_json")
    private String modelEditorJson;

    /**
     * 流程 BPMN 2.0 XML
     * <p>
     * 用途：模型部署时优先使用本字段作为部署源（{@link org.flowable.engine.repository.DeploymentBuilder#addString}）。
     * <p>
     * 数据来源：前端 bpmn-editor 通过 {@code editorRef.value.getXml()} 获取标准 BPMN XML 后写入。
     * <p>
     * 与 {@link #modelEditorJson} 的关系：
     * <ul>
     *   <li>modelEditorJson：保存 bpmn.js 渲染所需的 Flowable 编辑器 JSON（含 stencil/bounds/rootShape 等视图信息）</li>
     *   <li>bpmnXml：保存标准 BPMN 2.0 XML（用于部署到 Flowable 引擎）</li>
     * </ul>
     * 修复历史：Flowable 8.0.0 已移除 BpmnJsonConverter（官方不再发布 flowable-json-converter，
     * "We no longer support the Flowable UI applications"），无法再把 modelEditorJson 转为 BpmnModel，
     * 因此单独存一份 XML 用于部署。
     */
    @TableField("bpmn_xml")
    private String bpmnXml;

    /** SVG流程图 */
    @TableField("model_svg_xml")
    private String svgXml;

    /** 表单JSON配置 */
    @TableField("form_json")
    private String formJson;

    /** 状态: 'draft'-草稿, 'published'-已发布 */
    @TableField("status")
    private String status;

    /** 删除标志: 0-正常, 1-已删除 */
    @TableField("del_flag")
    private Integer delFlag;

    // ==================== 兼容老 service 的别名方法 ====================

    /** 兼容 getKey() -> getModelKey() */
    public String getKey() {
        return this.modelKey;
    }

    /** 兼容 setKey(String) -> setModelKey(String) */
    public void setKey(String key) {
        this.modelKey = key;
    }

    /** 兼容 getCateid() -> getCategoryId() */
    public String getCateid() {
        return this.categoryId;
    }

    /**
     * 兼容 setCateid(Long) - 老代码传 Long 进来
     * DB 列 category_id 是 varchar(64)，自动 toString 写入
     */
    public void setCateid(Long cateid) {
        this.categoryId = cateid == null ? null : String.valueOf(cateid);
    }

    /** 兼容 setCateid(String) - 接受字符串（DTO 直接传 String 也能用） */
    public void setCateid(String cateid) {
        this.categoryId = cateid;
    }

    /**
     * 兼容 getModelId() - DB 实际没有 model_id 列，返回主键 id 的字符串形式
     * （老代码 getModelId 拿到 String 拼 URL/JSON 用）
     */
    public String getModelId() {
        return this.id == null ? null : String.valueOf(this.id);
    }

    /** 兼容 setModelId(String) - DB 没有 model_id 列，无害忽略（旧代码一直在写无效字段） */
    public void setModelId(String modelId) {
        // 表里没有此列，保留兼容签名但不持久化。如有需要可写回 modelKey：
        // if (modelId != null && this.modelKey == null) this.modelKey = modelId;
    }

    /** 兼容 getModelName() -> getName() */
    public String getModelName() {
        return this.name;
    }

    /** 兼容 setModelName(String) -> setName(String) */
    public void setModelName(String modelName) {
        this.name = modelName;
    }
}

package org.flowengine.workflow.domain.model.definition;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

/**
 * 流程模型领域模型（fe_wf_model 表，历史 ModelMapper 列集）。
 * <p>
 * 字段与 {@code ModelPO} 的 18 个持久化字段逐字同名同序平移，
 * 保留 getKey/setKey/getCateid 兼容别名（与 PO 的别名方法同语义），
 * 让 ExternalUseService / FlowableModelEditorService 的调用点纯类型替换。
 * <p>
 * 与 {@link WorkflowModel}（WorkflowModelMapper 52 字段列集）刻意分立：
 * 同表两套 Mapper 列集不同源（第八批「同名第二数据源不合并」先例口径），
 * 本模型的 updateById 走 ModelMapper，整行读改写时非 null 字段写回口径
 * 与旧 PO 直连一致，不得换用 WorkflowModelRepository 替代。
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class Model {

    /** 主键 */
    private Long id;

    /** 业务键 */
    private String modelKey;

    /** 名称 */
    private String name;

    /** 流程版本 */
    private Integer version;

    /** 分类业务ID，指向 fe_wf_category.id（bigint） */
    private Long categoryId;

    /** 描述 */
    private String description;

    /** 自动编号计数器 */
    private Integer autoBeginNumber;

    /** 自动编号显示长度 */
    private Integer autoNumberLength;

    /** 自动工作名称表达式 */
    private String workNameExpression;

    /** 最大自动编号 */
    private Integer maxNumber;

    /** 创建人 */
    private String creator;

    /** 创建时间 */
    private LocalDateTime creatime;

    /** BPMN编辑器JSON */
    private String modelEditorJson;

    /** 流程 BPMN 2.0 XML */
    private String bpmnXml;

    /** SVG流程图 */
    private String svgXml;

    /** 表单JSON配置 */
    private String formJson;

    /** 状态: 'draft'-草稿, 'published'-已发布 */
    private String status;

    /** 删除标志: 0-正常, 1-已删除 */
    private Integer delFlag;

    // ==================== 与 ModelPO 一致的兼容别名 ====================

    /** 兼容 getKey() -> getModelKey()（与 ModelPO 别名同语义） */
    public String getKey() {
        return this.modelKey;
    }

    /** 兼容 setKey(String) -> setModelKey(String)（与 ModelPO 别名同语义） */
    public void setKey(String key) {
        this.modelKey = key;
    }

    /** 兼容 getCateid() -> getCategoryId()（与 ModelPO 别名同语义） */
    public Long getCateid() {
        return this.categoryId;
    }
}
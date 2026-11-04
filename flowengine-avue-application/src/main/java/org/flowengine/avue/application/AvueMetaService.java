package org.flowengine.avue.application;

import lombok.RequiredArgsConstructor;
import org.flowengine.avue.application.dto.AvueFieldVO;
import org.flowengine.avue.application.support.AvueTableMetaService;
import org.flowengine.avue.application.support.AvueTypeMapping;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.form.application.formdata.FormSchema;
import org.flowengine.form.application.formdata.FormSchemaParser;
import org.flowengine.form.application.formdata.FormTableManagerService;
import org.flowengine.form.infrastructure.persistence.po.FrmFieldMetaPO;
import org.flowengine.workflow.application.step.BpmnStepNameResolver;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 20261003-chenweihua：Avue 列候选字段解析（R2-1 / R2-2）
 * <p>
 * 两类来源统一出口：
 * 1. 常规表单——已发布的走 fe_frm_field_meta（物理列真实存在），未发布的解析 form_design_content JSON 兜底；
 * 2. 流程步骤表单——先按流程+步骤定位绑定表单，再叠加 fe_wf_form_field_link 的可见/可编辑/必填。
 * <p>
 * 只读：本服务不写任何表，也不参与流程流转。
 */
@Service
@RequiredArgsConstructor
public class AvueMetaService {

    /** 流程实例列候选：业务表里本就存在的系统列，勾选后由数据执行器联查展示 */
    private static final Map<String, String> INSTANCE_COLUMNS = new LinkedHashMap<>();

    static {
        INSTANCE_COLUMNS.put("data_status", "流程状态");
        INSTANCE_COLUMNS.put("business_status", "业务状态");
        INSTANCE_COLUMNS.put("starter", "发起人");
        INSTANCE_COLUMNS.put("submit_time", "提交时间");
        INSTANCE_COLUMNS.put("step_id", "当前步骤");
        INSTANCE_COLUMNS.put("current_handler", "当前处理人");
    }

    private final JdbcTemplate jdbcTemplate;
    private final AvueTableMetaService tableMetaService;
    private final FormSchemaParser schemaParser;
    private final FormTableManagerService tableManager;
    /**
     * 20261104-chenweihua：步骤下拉的中文名回填器，只在读侧使用、不落库。
     * 复用 workflow 的 BpmnStepNameResolver，避免与步骤设置页出现两套名称兜底规则。
     */
    private final BpmnStepNameResolver bpmnStepNameResolver;

    /**
     * 解析字段列表
     *
     * @param source      form=常规表单 flow_step=流程步骤表单
     * @param formKey     表单 key（source=flow_step 时可为空，由步骤自动带出）
     * @param formVersion 表单版本（可空，取最新）
     * @param flowId      流程定义 ID（source=flow_step 必填）
     * @param stepKey     步骤 key（source=flow_step 必填）
     * @param draft       true=表单未发布，直接解析设计态 JSON
     */
    public List<AvueFieldVO> resolveFields(String source, String formKey, Integer formVersion,
                                           String flowId, String stepKey, boolean draft) {
        if ("flow_step".equals(source)) {
            return resolveFlowStepFields(flowId, stepKey, formVersion, draft);
        }
        return resolveFormFields(formKey, formVersion, draft, "form");
    }

    /**
     * 步骤下拉：给绑定面板的"流程 → 步骤"级联用
     */
    public List<Map<String, Object>> listSteps(String flowId) {
        if (flowId == null || flowId.isBlank()) {
            return List.of();
        }
        List<Map<String, Object>> rows = jdbcTemplate.queryForList(
                "SELECT step_id, step_key, step_name, form_key FROM fe_wf_step_definition "
                        + "WHERE CAST(definition_id AS TEXT) = ? AND del_flag = 0 ORDER BY id",
                flowId);
        backfillStepNames(flowId, rows);
        return rows;
    }

    /**
     * 20261104-chenweihua：把"其实是 BPMN 节点 ID"的 step_name 回填成用户在流程设计器里录入的步骤名。
     * <p>根因：流程发布链路（{@code FlowModelApplicationService#doDeployWithLock}）只写 fe_wf_model
     * 与 fe_wf_proc_info，压根不写 fe_wf_step_definition；该表的行全靠步骤设置页提交时带上 stepName，
     * 前端没带时 MyBatis-Plus 的 NOT_NULL 策略直接把列省略 → step_name 为 NULL，
     * 或历史数据里被写成节点 ID（Activity_xxx）。绑定面板据此渲染，用户就看到一串英文 ID。
     * <p>这里只改读取返回值、不落库：存量数据立即生效，且不碰任何写入入口，影响面最小。
     * 名称解析与"何时算需要回填"的判定完全交给 {@link BpmnStepNameResolver}，
     * 与步骤设置页共用同一套规则，避免两处兜底漂移。
     * <p>性能：先扫一遍有没有需要回填的行，名称本来就正常的流程一次模型查询也不发；
     * resolveStepNames 内部已 try/catch 且永不返回 null，故此处无需再包异常。
     */
    private void backfillStepNames(String flowId, List<Map<String, Object>> rows) {
        if (rows.isEmpty()) {
            return;
        }
        for (Map<String, Object> row : rows) {
            String stepId = bpmnNodeId(row);
            if (bpmnStepNameResolver.needsBackfill(stepId, str(row.get("step_name")))) {
                Map<String, String> names = bpmnStepNameResolver.resolveStepNames(flowId);
                if (names.isEmpty()) {
                    return;
                }
                rows.forEach(r -> applyStepName(r, names));
                return;
            }
        }
    }

    /** 单行回填：仍按 needsBackfill 判定，用户自定义过的名字一律保留 */
    private void applyStepName(Map<String, Object> row, Map<String, String> names) {
        String stepId = bpmnNodeId(row);
        if (!bpmnStepNameResolver.needsBackfill(stepId, str(row.get("step_name")))) {
            return;
        }
        String realName = names.get(stepId);
        if (realName != null && !realName.isBlank()) {
            row.put("step_name", realName);
        }
    }

    /**
     * BPMN 节点 ID 取法：优先 step_id，缺失时退 step_key。
     * 与 {@code StepDefinitionApplicationService} 里的回填口径保持一致。
     */
    private String bpmnNodeId(Map<String, Object> row) {
        String stepId = str(row.get("step_id"));
        return stepId != null && !stepId.isBlank() ? stepId : str(row.get("step_key"));
    }

    private List<AvueFieldVO> resolveFlowStepFields(String flowId, String stepKey, Integer formVersion, boolean draft) {
        if (flowId == null || flowId.isBlank() || stepKey == null || stepKey.isBlank()) {
            throw new ServiceException("请选择流程与步骤");
        }
        List<Map<String, Object>> steps = jdbcTemplate.queryForList(
                "SELECT step_id, form_key FROM fe_wf_step_definition "
                        + "WHERE CAST(definition_id AS TEXT) = ? AND step_key = ? AND del_flag = 0 LIMIT 1",
                flowId, stepKey);
        if (steps.isEmpty()) {
            throw new ServiceException("流程步骤不存在：" + stepKey);
        }
        Map<String, Object> step = steps.get(0);
        String stepFormKey = (String) step.get("form_key");
        if (stepFormKey == null || stepFormKey.isBlank()) {
            throw new ServiceException("该步骤尚未绑定表单，请先在流程建模器中绑定");
        }
        List<AvueFieldVO> fields = resolveFormFields(stepFormKey, formVersion, draft, "flow_step");
        applyFieldLink(fields, str(step.get("step_id")));
        fields.addAll(instanceColumns());
        return fields;
    }

    private List<AvueFieldVO> resolveFormFields(String formKey, Integer formVersion, boolean draft, String source) {
        if (formKey == null || formKey.isBlank()) {
            throw new ServiceException("表单 key 不能为空");
        }
        if (!draft) {
            AvueTableMetaService.TableMeta meta = tableMetaService.resolve(formKey, formVersion);
            if (meta != null && !meta.getFields().isEmpty()) {
                return fromFieldMetas(meta.getFields(), source);
            }
        }
        // 未发布表单：物理表还没建，直接解析设计态 JSON，让配置者先把列配好
        return fromFormDesign(formKey, formVersion, source);
    }

    private List<AvueFieldVO> fromFieldMetas(List<FrmFieldMetaPO> metas, String source) {
        List<AvueFieldVO> list = new ArrayList<>(metas.size());
        for (FrmFieldMetaPO meta : metas) {
            list.add(new AvueFieldVO()
                    .setProp(meta.getFieldName())
                    .setLabel(meta.getDbComment() == null || meta.getDbComment().isBlank()
                            ? meta.getFieldName() : meta.getDbComment())
                    .setColumnType(AvueTypeMapping.toAvueType(meta.getWidgetType(), meta.getDbType()))
                    .setPhysicalColumn(meta.getDbColumn())
                    .setDbType(meta.getDbType())
                    .setRequired(meta.getNullable() != null && meta.getNullable() == 0)
                    .setVisible(Boolean.TRUE)
                    .setEditable(Boolean.TRUE)
                    .setSource(source));
        }
        return list;
    }

    private List<AvueFieldVO> fromFormDesign(String formKey, Integer formVersion, String source) {
        Integer formId = parseFormId(formKey);
        if (formId == null) {
            throw new ServiceException("无法从表单 key 解析表单 ID：" + formKey);
        }
        int version = formVersion != null && formVersion > 0 ? formVersion : latestDesignVersion(formId);
        FormSchema schema = schemaParser.parseFromFormDesign(formId, version);
        List<FormSchema.FieldSchema> fields = schema.getFields();
        if (fields == null || fields.isEmpty()) {
            throw new ServiceException("表单尚未发布，且设计内容中没有可用字段");
        }
        List<AvueFieldVO> list = new ArrayList<>(fields.size());
        for (FormSchema.FieldSchema field : fields) {
            String fieldName = field.getFieldName();
            list.add(new AvueFieldVO()
                    .setProp(fieldName)
                    .setLabel(field.getTitle() == null || field.getTitle().isBlank() ? fieldName : field.getTitle())
                    .setColumnType(AvueTypeMapping.toAvueType(field.getWidgetType(), field.getDbType()))
                    .setPhysicalColumn("f_" + FormTableManagerService.sanitizeFieldName(fieldName))
                    .setDbType(field.getDbType())
                    .setRequired(field.getNullable() != null && field.getNullable() == 0)
                    .setVisible(Boolean.TRUE)
                    .setEditable(Boolean.TRUE)
                    .setSource(source));
        }
        return list;
    }

    /**
     * 叠加步骤字段权限：隐藏的字段不进表格，只读/必填属性同步给 avue column
     */
    private void applyFieldLink(List<AvueFieldVO> fields, String stepId) {
        if (stepId == null || stepId.isBlank()) {
            return;
        }
        List<Map<String, Object>> links = jdbcTemplate.queryForList(
                "SELECT field_name, field_label, is_visible, is_editable, is_required "
                        + "FROM fe_wf_form_field_link WHERE CAST(step_id AS TEXT) = ? AND del_flag = 0",
                stepId);
        if (links.isEmpty()) {
            return;
        }
        Map<String, Map<String, Object>> byField = new LinkedHashMap<>();
        for (Map<String, Object> link : links) {
            byField.put(str(link.get("field_name")), link);
        }
        fields.removeIf(field -> {
            Map<String, Object> link = byField.get(field.getProp());
            if (link == null) {
                return false;
            }
            Object visible = link.get("is_visible");
            return visible instanceof Number && ((Number) visible).intValue() == 0;
        });
        for (AvueFieldVO field : fields) {
            Map<String, Object> link = byField.get(field.getProp());
            if (link == null) {
                continue;
            }
            Object editable = link.get("is_editable");
            if (editable instanceof Number) {
                field.setEditable(((Number) editable).intValue() != 0);
            }
            Object required = link.get("is_required");
            if (required instanceof Number) {
                field.setRequired(((Number) required).intValue() != 0);
            }
            Object label = link.get("field_label");
            if (label != null && !label.toString().isBlank()) {
                field.setLabel(label.toString());
            }
        }
    }

    /**
     * 实例列候选（流程状态等），供绑定面板勾选
     */
    public List<AvueFieldVO> instanceColumns() {
        List<AvueFieldVO> list = new ArrayList<>(INSTANCE_COLUMNS.size());
        INSTANCE_COLUMNS.forEach((column, label) -> list.add(new AvueFieldVO()
                .setProp(column)
                .setLabel(label)
                .setColumnType("input")
                .setPhysicalColumn(column)
                .setDbType("VARCHAR")
                .setRequired(Boolean.FALSE)
                .setVisible(Boolean.TRUE)
                .setEditable(Boolean.FALSE)
                .setSource("system")));
        return list;
    }

    /**
     * fd_1 → 1；本身就是数字时按表单 ID 处理（步骤表里存的可能是裸 ID）
     */
    private Integer parseFormId(String formKey) {
        String raw = FormTableManagerService.extractFormIdFromFormKey(formKey);
        if (raw == null || raw.isBlank()) {
            return null;
        }
        try {
            return Integer.valueOf(raw.trim());
        } catch (NumberFormatException e) {
            return null;
        }
    }

    private int latestDesignVersion(Integer formId) {
        List<Integer> versions = jdbcTemplate.queryForList(
                "SELECT form_version FROM form_design_content WHERE form_id = ? AND del_flag = 0 "
                        + "ORDER BY form_version DESC LIMIT 1", Integer.class, formId);
        if (versions.isEmpty()) {
            throw new ServiceException("表单设计内容不存在，formId=" + formId);
        }
        return versions.get(0);
    }

    private String str(Object value) {
        return value == null ? null : value.toString();
    }
}

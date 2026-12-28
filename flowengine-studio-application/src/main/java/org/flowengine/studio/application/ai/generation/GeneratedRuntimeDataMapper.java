package org.flowengine.studio.application.ai.generation;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.studio.application.document.StudioEventRow;
import org.flowengine.studio.application.document.StudioVariableRow;
import org.flowengine.studio.application.document.UiDocumentDomainMapper;
import org.flowengine.studio.application.dto.StudioEventBatchRequest;
import org.flowengine.studio.application.dto.StudioVariableBatchRequest;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * 20261227-chenweihua STUDIO-AI-12-R1：把生成产物（草稿预览/应用载荷中的页面级与节点级
 * events / variables）映射为运行期表 studio_event / studio_variable 的批量 upsert 项。
 * <p>
 * 口径与既有 UI Document v2 ↔ 存储映射 {@link UiDocumentDomainMapper} 保持一致（不新造第二套映射）：
 * <ul>
 *   <li>events：页面级 scope=page/nodeId=''，节点级 scope=component/nodeId=节点 id（含 children 递归）；
 *       triggerParam 文本化（数值按 JS 数字规则）；actions 序列化为 JSON 文本；enabled '1'/'0'；</li>
 *   <li>variables：scope global→global、page/local→page（与既有「local 映射时降级为 page」同口径）；
 *       boolean 写 'true'/'false'；valueType 取变量 type（text/number/boolean/color）。</li>
 * </ul>
 * 仅产生新增行（id/revision 为空，由应用服务插入）；不删除既有行。空/缺字段返回空列表（调用方 no-op）。
 */
public final class GeneratedRuntimeDataMapper {

    private static final ObjectMapper MAPPER = new ObjectMapper();

    private GeneratedRuntimeDataMapper() {
    }

    /**
     * 页面级事件 + 节点级事件 → studio_event 批量 upsert 项（按页面事件在前、节点事件在后的顺序赋 sortNo）。
     *
     * @param pageEvents 页面级 studioEvent 列表（可为 null/空）
     * @param nodes      画布节点列表（每个节点可携带 events 数组；可为 null/空）
     */
    public static List<StudioEventBatchRequest.StudioEventUpsertItem> toEventUpserts(
            List<Map<String, Object>> pageEvents, List<Map<String, Object>> nodes) {
        boolean hasPageEvents = pageEvents != null && !pageEvents.isEmpty();
        boolean hasNodeEvents = false;
        if (nodes != null) {
            for (Map<String, Object> node : nodes) {
                if (node != null && node.get("events") instanceof List<?> list && !list.isEmpty()) {
                    hasNodeEvents = true;
                    break;
                }
            }
        }
        if (!hasPageEvents && !hasNodeEvents) {
            return List.of();
        }
        ObjectNode doc = MAPPER.createObjectNode();
        if (hasPageEvents) {
            assertEventsShape(pageEvents, null);
            doc.set("events", MAPPER.valueToTree(pageEvents));
        }
        if (hasNodeEvents) {
            ArrayNode nodeArray = doc.putArray("nodes");
            for (Map<String, Object> node : nodes) {
                if (node == null) {
                    continue;
                }
                Object rawEvents = node.get("events");
                if (rawEvents == null) {
                    continue;
                }
                if (!(rawEvents instanceof List<?> list)) {
                    throw new ServiceException("草稿节点事件数据损坏，请重新生成");
                }
                if (list.isEmpty()) {
                    continue;
                }
                String nodeId = node.get("id") == null ? "" : String.valueOf(node.get("id")).trim();
                assertEventsShape(list, nodeId);
                ObjectNode nodeDoc = nodeArray.addObject();
                nodeDoc.put("id", nodeId);
                nodeDoc.set("events", MAPPER.valueToTree(list));
            }
        }
        List<StudioEventRow> rows = UiDocumentDomainMapper.documentEventsToStudioRecords(doc, "", "");
        List<StudioEventBatchRequest.StudioEventUpsertItem> upserts = new ArrayList<>(rows.size());
        for (StudioEventRow row : rows) {
            if (row.trigger() == null || row.trigger().isBlank()) {
                throw new ServiceException("草稿事件缺少触发器，请重新生成");
            }
            if ("component".equals(row.scope()) && (row.nodeId() == null || row.nodeId().isBlank())) {
                throw new ServiceException("草稿节点事件缺少节点ID，请重新生成");
            }
            StudioEventBatchRequest.StudioEventUpsertItem item =
                    new StudioEventBatchRequest.StudioEventUpsertItem();
            item.setNodeId("page".equals(row.scope()) ? "" : row.nodeId());
            item.setScope(row.scope());
            item.setTrigger(row.trigger());
            item.setTriggerParam(row.triggerParam());
            item.setActions(row.actions());
            item.setSortNo(upserts.size());
            item.setEnabled(row.enabled());
            upserts.add(item);
        }
        return upserts;
    }

    /**
     * 变量定义（VariableDef）→ studio_variable 批量 upsert 项。
     *
     * @param variables 页面变量列表（可为 null/空）
     * @param projectId 项目 ID 字符串（仅用于既有映射上下文）
     * @param pageId    页面 ID 字符串（仅用于既有映射上下文）
     */
    public static List<StudioVariableBatchRequest.StudioVariableUpsertItem> toVariableUpserts(
            List<Map<String, Object>> variables, String projectId, String pageId) {
        if (variables == null || variables.isEmpty()) {
            return List.of();
        }
        ObjectNode doc = MAPPER.createObjectNode();
        doc.set("variables", MAPPER.valueToTree(variables));
        List<StudioVariableRow> rows =
                UiDocumentDomainMapper.documentVariablesToStudioRecords(doc, projectId, pageId);
        List<StudioVariableBatchRequest.StudioVariableUpsertItem> upserts = new ArrayList<>(rows.size());
        for (StudioVariableRow row : rows) {
            if (row.name() == null || row.name().isBlank()) {
                throw new ServiceException("草稿变量缺少变量名，请重新生成");
            }
            if (row.valueType() == null || row.valueType().isBlank()) {
                throw new ServiceException("草稿变量缺少类型，请重新生成");
            }
            StudioVariableBatchRequest.StudioVariableUpsertItem item =
                    new StudioVariableBatchRequest.StudioVariableUpsertItem();
            item.setScope(row.scope());
            item.setName(row.name());
            item.setValue(row.value());
            item.setValueType(row.valueType());
            item.setSortNo(upserts.size());
            upserts.add(item);
        }
        return upserts;
    }

    /**
     * 生成事件形状防护：草稿来自已校验协议，若被破坏（非对象/缺触发器/缺动作链/节点事件缺 nodeId）
     * 显式拒绝而不是静默丢弃或写入空动作链。
     */
    private static void assertEventsShape(List<?> events, String componentNodeId) {
        for (Object raw : events) {
            if (!(raw instanceof Map<?, ?> event)) {
                throw new ServiceException("草稿事件数据损坏，请重新生成");
            }
            Object trigger = event.get("trigger");
            if (trigger == null || String.valueOf(trigger).isBlank()) {
                throw new ServiceException("草稿事件缺少触发器，请重新生成");
            }
            Object actions = event.get("actions");
            if (!(actions instanceof List<?> actionList) || actionList.isEmpty()) {
                throw new ServiceException("草稿事件缺少动作链，请重新生成");
            }
            if (componentNodeId != null && componentNodeId.isBlank()) {
                throw new ServiceException("草稿节点事件缺少节点ID，请重新生成");
            }
        }
    }
}

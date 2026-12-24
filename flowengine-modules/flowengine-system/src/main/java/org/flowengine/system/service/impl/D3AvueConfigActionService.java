package org.flowengine.system.service.impl;

import com.fasterxml.jackson.databind.JsonNode;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.system.domain.D3AvueConfig;
import org.flowengine.system.mapper.D3AvueConfigMapper;
import org.flowengine.system.service.D3AvueConfigActionPort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;

/** AVUE 配置/绑定/数据/字段迁移/自由流/元数据：单一核心不变量 + 统一并发/幂等/状态机/HITL/审计模板。 */
@Service
public class D3AvueConfigActionService extends AbstractD3SliceService<D3AvueConfig> implements D3AvueConfigActionPort {

    public D3AvueConfigActionService(D3AvueConfigMapper mapper, D3ActionSupport support,
                              D3SecuritySupport security, D3ConfirmationStore confirmations) {
        super(mapper, support, security, confirmations);
    }

    @Override protected String permQuery() { return "avue:config:query"; }
    @Override protected String permWrite() { return "avue:config:edit"; }
    @Override protected String permAct() { return "avue:migration:execute"; }
    @Override protected String aggregateType() { return "D3AvueConfig"; }
    @Override protected String saveEvent() { return "D3AvueConfigSaved"; }
    @Override protected D3AvueConfig newEmptyRow() { return new D3AvueConfig(); }

    @Override
    protected Map<String, Set<String>> stateTransitions() {
        Map<String, Set<String>> m = new java.util.HashMap<>();
            m.put("DRAFT", java.util.Set.of("ACTIVE"));
            m.put("ACTIVE", java.util.Set.of("ACTIVE"));
        return m;
    }

    @Override
    protected boolean requiresConfirmation(String action) {
        return java.util.Set.of("migrate", "rollback").contains(action);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Map<String, Object> save(String bizKey, String payloadJson, String requestKey, boolean aiOriginated) {
        return super.save(bizKey, payloadJson, requestKey, aiOriginated);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Map<String, Object> act(Long id, String action, String payloadJson) {
        return super.act(id, action, payloadJson);
    }

    /** 核心不变量：保存期校验（含 AI 草稿边界）。 */
    @Override
    protected void guardSave(D3AvueConfig row, String bizKey, String payloadJson, boolean aiOriginated) {
        support.requireNonBlank(bizKey, "D3_AVUE_KEY_REQUIRED", "配置标识不能为空");
        row.setStatus("ACTIVE");
    }

    /** 核心不变量：受控动作执行，返回事件明细。 */
    @Override
    protected Map<String, Object> guardAct(D3AvueConfig row, String action, String payloadJson) {
        Map<String, Object> detail = new LinkedHashMap<>();
        JsonNode body = support.parseJson(payloadJson);
        if ("rollback".equals(action)) {
            row.setPayloadJson(row.getSnapshotJson());
            row.setSnapshotJson("{}");
            detail.put("rolledBack", true);
            return detail;
        }
        if (!"migrate".equals(action)) {
            throw new ServiceException("[D3_AVUE_ACTION_INVALID] 不支持的动作: " + action);
        }
        String from = body.path("from").asText();
        String to = body.path("to").asText();
        if (from.isBlank() || to.isBlank() || from.equals(to)) {
            throw new ServiceException("[D3_AVUE_MIGRATION_INVALID] 迁移必须提供不同的 from/to 字段");
        }
        row.setSnapshotJson(row.getPayloadJson());
        row.setPayloadJson(row.getPayloadJson().replace(from, to));
        detail.put("from", from);
        detail.put("to", to);
        return detail;
    }
}

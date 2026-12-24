package org.flowengine.system.service.impl;

import com.fasterxml.jackson.databind.JsonNode;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.system.domain.D3StudioProject;
import org.flowengine.system.mapper.D3StudioProjectMapper;
import org.flowengine.system.service.D3StudioProjectActionPort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;

/** Studio 项目/页面/画布/组件/模板/素材：单一核心不变量 + 统一并发/幂等/状态机/HITL/审计模板。 */
@Service
public class D3StudioProjectActionService extends AbstractD3SliceService<D3StudioProject> implements D3StudioProjectActionPort {

    public D3StudioProjectActionService(D3StudioProjectMapper mapper, D3ActionSupport support,
                              D3SecuritySupport security, D3ConfirmationStore confirmations) {
        super(mapper, support, security, confirmations);
    }

    @Override protected String permQuery() { return "studio:template:list"; }
    @Override protected String permWrite() { return "studio:template:save"; }
    @Override protected String permAct() { return "studio:template:save"; }
    @Override protected String aggregateType() { return "D3StudioProject"; }
    @Override protected String saveEvent() { return "D3StudioSaved"; }
    @Override protected D3StudioProject newEmptyRow() { return new D3StudioProject(); }

    @Override
    protected Map<String, Set<String>> stateTransitions() {
        Map<String, Set<String>> m = new java.util.HashMap<>();
            m.put("DRAFT", java.util.Set.of("ACTIVE"));
            m.put("ACTIVE", java.util.Set.of("ACTIVE"));
        return m;
    }

    @Override
    protected boolean requiresConfirmation(String action) {
        return java.util.Set.of("rollback").contains(action);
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
    protected void guardSave(D3StudioProject row, String bizKey, String payloadJson, boolean aiOriginated) {
        support.requireNonBlank(bizKey, "D3_STUDIO_KEY_REQUIRED", "项目标识不能为空");
        security.assertNoUnsafeHtml(support.parseJson(payloadJson), "D3_STUDIO_XSS_BLOCKED");
        row.setStatus("ACTIVE");
    }

    /** 核心不变量：受控动作执行，返回事件明细。 */
    @Override
    protected Map<String, Object> guardAct(D3StudioProject row, String action, String payloadJson) {
        Map<String, Object> detail = new LinkedHashMap<>();
        if (!"rollback".equals(action)) {
            throw new ServiceException("[D3_STUDIO_ACTION_INVALID] 不支持的动作: " + action);
        }
        String before = row.getSnapshotJson();
        if (before == null || before.isBlank() || "{}".equals(before)) {
            throw new ServiceException("[D3_STUDIO_NO_SNAPSHOT] 无可回滚的版本快照");
        }
        row.setPayloadJson(before);
        row.setSnapshotJson("{}");
        detail.put("rolledBack", true);
        return detail;
    }
}

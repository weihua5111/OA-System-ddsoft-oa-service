package org.flowengine.indicator.application.support;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.utils.ServletUtils;
import org.flowengine.common.satoken.utils.LoginHelper;
import org.flowengine.indicator.domain.model.IndOpsLogEntry;
import org.flowengine.indicator.domain.repository.IndOpsRepository;
import org.springframework.stereotype.Component;

/**
 * 20261115-chenweihua
 * 写操作审计留痕（任务书 §7.4：21 个写端点全部写 ind_ops_log）。
 * 在写服务的事务内调用：审计失败随事务回滚，不允许「写成功但没留痕」。
 * 操作人/部门取认证上下文（LoginHelper），IP 取请求上下文，不读前端自证头（§7.3）。
 *
 * <p>前后快照用私有 ObjectMapper（NON_NULL）：不复用全局 Number→String 口径，
 * 快照是内部取证数据，保留数值原貌便于对账。快照序列化失败降级为 null 并告警，
 * 不因取证格式问题阻断业务写入。</p>
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class IndAuditWriter {

    private static final ObjectMapper MAPPER = new ObjectMapper();

    static {
        MAPPER.setSerializationInclusion(JsonInclude.Include.NON_NULL);
    }

    private final IndOpsRepository opsRepository;

    /** 变更前快照：必须在修改对象<b>之前</b>调用，否则前后快照相同失去取证意义 */
    public String snapshot(Object obj) {
        if (obj == null) {
            return null;
        }
        try {
            return MAPPER.writeValueAsString(obj);
        } catch (Exception e) {
            log.warn("[指标审计] 快照序列化失败，降级为空：{}", e.getMessage());
            return null;
        }
    }

    /** 追加审计日志（前后快照已序列化） */
    public void write(String action, String objectType, String objectId, String beforeJson, String afterJson) {
        IndOpsLogEntry entry = new IndOpsLogEntry();
        entry.setUserId(LoginHelper.getUserId());
        String nickName = LoginHelper.getNickName();
        entry.setUserName(nickName != null && !nickName.isBlank() ? nickName : LoginHelper.getUsername());
        entry.setDept(LoginHelper.getDeptName());
        entry.setAction(action);
        entry.setObjectType(objectType);
        entry.setObjectId(objectId);
        entry.setBeforeJson(beforeJson);
        entry.setAfterJson(afterJson);
        entry.setIp(clientIp());
        opsRepository.appendLog(entry);
    }

    /** 便捷重载：前后对象都未序列化时直接传对象（适用于新建类无前置快照的写操作） */
    public void write(String action, String objectType, String objectId, Object before, Object after) {
        write(action, objectType, objectId, snapshot(before), snapshot(after));
    }

    private String clientIp() {
        try {
            return ServletUtils.getClientIP();
        } catch (Exception e) {
            // 无请求上下文（如内部调用）时 IP 留空，不阻断审计
            return null;
        }
    }
}
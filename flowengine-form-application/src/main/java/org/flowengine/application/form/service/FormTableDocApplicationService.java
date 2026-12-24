package org.flowengine.application.form.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.tenant.helper.TenantHelper;
import org.flowengine.common.tenant.helper.TenantIsolationGuard;
import org.flowengine.domain.model.form.aggregate.FormTableDoc;
import org.flowengine.domain.model.form.aggregate.FormTableDocContent;
import org.flowengine.domain.model.form.repository.FormTableDocRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.function.Supplier;

/**
 * 表单数据表文档应用服务（fe_form_table_doc / fe_form_table_content）。
 *
 * <p>ADR-002 C 类：原仅由 AI 能力处理器直写两张表，此处补齐领域入口，
 * 能力 form.table.create 改为调用本服务。</p>
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class FormTableDocApplicationService {

    private final FormTableDocRepository repository;

    /**
     * 新建表单数据表文档及首版内容。
     *
     * @param tenantId 显式租户（必须非空，且不得与当前会话租户冲突）
     * @param userId   操作人（创建人/更新人）
     * @param docName  文档名称，必填，<=200
     * @param docType  文档类型，可空，默认 form，<=50
     * @param content  文档内容，可空，<=200000
     */
    @Transactional(rollbackFor = Exception.class)
    public Map<String, Object> create(String tenantId, String userId, String docName,
                                      String docType, String content) {
        if (userId == null || userId.isBlank()) {
            throw new IllegalArgumentException("缺少当前员工身份");
        }
        String uid = userId.trim();
        String name = docName == null ? "" : docName.trim();
        if (name.isEmpty()) {
            throw new IllegalArgumentException("docName 不能为空");
        }
        if (name.length() > 200) {
            throw new IllegalArgumentException("docName 长度不能超过 200");
        }
        String type = docType == null ? "" : docType.trim();
        if (type.length() > 50) {
            throw new IllegalArgumentException("docType 长度不能超过 50");
        }
        if (type.isEmpty()) {
            type = "form";
        }
        String body = content == null ? "" : content.trim();
        if (body.length() > 200000) {
            throw new IllegalArgumentException("content 长度不能超过 200000");
        }
        final String finalType = type;
        final String finalBody = body;
        String tenant = TenantIsolationGuard.requireTenantForRequest(tenantId,
                "FormTableDocApplicationService.create");
        return inTenant(tenant, () -> {
            FormTableDoc doc = FormTableDoc.create(name, finalType, tenant, uid);
            FormTableDocContent docContent = FormTableDocContent.create(finalBody, tenant, uid);
            FormTableDoc saved = repository.saveWithContent(doc, docContent);
            if (saved == null || saved.getId() == null) {
                throw new IllegalStateException("表单数据表文档创建失败");
            }
            Map<String, Object> out = new LinkedHashMap<>();
            out.put("docId", String.valueOf(saved.getId()));
            out.put("docName", name);
            out.put("created", true);
            return out;
        });
    }

    /**
     * 绑定目标租户执行并恢复外层动态租户，避免嵌套调用破坏外层上下文。
     */
    private static <T> T inTenant(String tenant, Supplier<T> action) {
        String previous = TenantHelper.getDynamic();
        TenantHelper.setDynamic(tenant);
        try {
            return action.get();
        } finally {
            if (previous == null || previous.isBlank()) {
                TenantHelper.clearDynamic();
            } else {
                TenantHelper.setDynamic(previous);
            }
        }
    }
}

package org.flowengine.workflow.infrastructure.adapter;

import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import lombok.RequiredArgsConstructor;
import org.flowengine.common.tenant.helper.TenantHelper;
import org.flowengine.workflow.domain.model.instance.ProcessInstanceDraft;
import org.flowengine.workflow.domain.repository.ProcessInstanceDraftRepository;
import org.flowengine.workflow.infrastructure.workflow.mapper.ProcessInstanceDraftMapper;
import org.flowengine.workflow.infrastructure.workflow.persistence.ProcessInstanceDraftPO;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.stream.Collectors;

/**
 * 流程实例草稿仓储适配器（AD-002 第十二批）。
 * <p>
 * Wrapper 拼装（{@code eq business_key}）与 {@code TenantHelper.ignore} 跳租户口径
 * 原样从 application 调用点平移至此，SQL 形状与迁移前逐字一致。
 */
@Component
@RequiredArgsConstructor
public class ProcessInstanceDraftRepositoryAdapter implements ProcessInstanceDraftRepository {

    private final ProcessInstanceDraftMapper processInstanceDraftMapper;

    @Override
    public List<ProcessInstanceDraft> findByBusinessKeyIgnoreTenant(String businessKey) {
        List<ProcessInstanceDraftPO> rows = TenantHelper.ignore(() ->
                processInstanceDraftMapper.selectList(
                        new QueryWrapper<ProcessInstanceDraftPO>().eq("business_key", businessKey)));
        if (rows == null) {
            return List.of();
        }
        return rows.stream().map(this::toDomain).collect(Collectors.toList());
    }

    /** PO→领域模型：十一字段全量平移（definition_key→processDefinitionKey 为既有命名映射）。 */
    private ProcessInstanceDraft toDomain(ProcessInstanceDraftPO po) {
        if (po == null) {
            return null;
        }
        return ProcessInstanceDraft.builder()
                .id(po.getId())
                .processDefinitionKey(po.getDefinitionKey())
                .businessKey(po.getBusinessKey())
                .formData(po.getFormData())
                .draftData(po.getDraftData())
                .createUser(po.getCreateUser())
                .tenantId(po.getTenantId())
                .createBy(po.getCreateBy())
                .createTime(po.getCreateTime())
                .updateBy(po.getUpdateBy())
                .updateTime(po.getUpdateTime())
                .build();
    }
}

package org.flowengine.workflow.infrastructure.adapter;

import lombok.RequiredArgsConstructor;
import org.flowengine.workflow.domain.model.instance.SubmitSnapshot;
import org.flowengine.workflow.domain.repository.SubmitSnapshotRepository;
import org.flowengine.workflow.infrastructure.workflow.mapper.SubmitSnapshotMapper;
import org.flowengine.workflow.infrastructure.workflow.persistence.SubmitSnapshotPO;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.stream.Collectors;

/**
 * 提交快照仓储适配器。
 *
 * <p>20261014-A0-2 第 6 批新增：领域模型 {@link SubmitSnapshot} 与持久化模型
 * {@link SubmitSnapshotPO} 之间手写逐字段互转，通过 {@link SubmitSnapshotMapper} 落库。
 * 不使用反射/BeanUtils，不吞异常，不加 {@code @Primary}。
 *
 * <p>注意：本表的读写走 Mapper 里手写的 {@code @Insert}（{@code created_at} 由 SQL 侧
 * {@code CURRENT_TIMESTAMP} 生成），因此 {@code createdAt} 在 insert 路径上不做回写，
 * 与迁移前行为一致。
 *
 * @author chenweihua
 * @since JDK 25
 */
@Component
@RequiredArgsConstructor
public class SubmitSnapshotRepositoryAdapter implements SubmitSnapshotRepository {

    private final SubmitSnapshotMapper submitSnapshotMapper;

    @Override
    public int insertSnapshot(SubmitSnapshot snapshot) {
        return submitSnapshotMapper.insertSnapshot(toPO(snapshot));
    }

    @Override
    public List<SubmitSnapshot> findByInstId(String instId) {
        List<SubmitSnapshotPO> poList = submitSnapshotMapper.selectByInstId(instId);
        if (poList == null) {
            return List.of();
        }
        return poList.stream()
                .map(SubmitSnapshotRepositoryAdapter::toDomain)
                .collect(Collectors.toList());
    }

    /**
     * PO 转领域模型（手写逐字段，禁反射/BeanUtils）。
     */
    private static SubmitSnapshot toDomain(SubmitSnapshotPO po) {
        if (po == null) {
            return null;
        }
        SubmitSnapshot domain = new SubmitSnapshot();
        domain.setId(po.getId());
        domain.setInstId(po.getInstId());
        domain.setTaskId(po.getTaskId());
        domain.setStepId(po.getStepId());
        domain.setUserId(po.getUserId());
        domain.setAction(po.getAction());
        domain.setBeforeJson(po.getBeforeJson());
        domain.setAfterJson(po.getAfterJson());
        domain.setDbStateJson(po.getDbStateJson());
        domain.setHealthy(po.getHealthy());
        domain.setIssues(po.getIssues());
        domain.setCreatedAt(po.getCreatedAt());
        return domain;
    }

    /**
     * 领域模型转 PO（手写逐字段，禁反射/BeanUtils）。
     */
    private static SubmitSnapshotPO toPO(SubmitSnapshot domain) {
        if (domain == null) {
            return null;
        }
        SubmitSnapshotPO po = new SubmitSnapshotPO();
        po.setId(domain.getId());
        po.setInstId(domain.getInstId());
        po.setTaskId(domain.getTaskId());
        po.setStepId(domain.getStepId());
        po.setUserId(domain.getUserId());
        po.setAction(domain.getAction());
        po.setBeforeJson(domain.getBeforeJson());
        po.setAfterJson(domain.getAfterJson());
        po.setDbStateJson(domain.getDbStateJson());
        po.setHealthy(domain.getHealthy());
        po.setIssues(domain.getIssues());
        po.setCreatedAt(domain.getCreatedAt());
        return po;
    }
}

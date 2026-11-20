package org.flowengine.oaproject.task.infrastructure.ct.repository;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import lombok.RequiredArgsConstructor;
import org.flowengine.oaproject.task.domain.ct.repository.StatusSchemeRepository;
import org.flowengine.oaproject.task.domain.ct.statemachine.StatusScheme;
import org.flowengine.oaproject.task.infrastructure.ct.entity.CtStatusPO;
import org.flowengine.oaproject.task.infrastructure.ct.entity.CtStatusSchemePO;
import org.flowengine.oaproject.task.infrastructure.ct.entity.CtTransitionPO;
import org.flowengine.oaproject.task.infrastructure.ct.mapper.CtStatusMapper;
import org.flowengine.oaproject.task.infrastructure.ct.mapper.CtStatusSchemeMapper;
import org.flowengine.oaproject.task.infrastructure.ct.mapper.CtTransitionMapper;
import org.springframework.stereotype.Repository;

import java.util.List;

/**
 * 20261116-chenweihua：状态方案仓储实现（ct 重构 T0-04）
 * 一次加载方案+状态+转换三表快照（每表一条查询，无 N+1）。
 */
@Repository
@RequiredArgsConstructor
public class StatusSchemeRepositoryImpl implements StatusSchemeRepository {

    private final CtStatusSchemeMapper schemeMapper;
    private final CtStatusMapper statusMapper;
    private final CtTransitionMapper transitionMapper;
    private final org.flowengine.oaproject.task.infrastructure.ct.mapper.CtTypeMapper typeMapper;

    @Override
    public StatusScheme loadDefault() {
        LambdaQueryWrapper<CtStatusSchemePO> w = new LambdaQueryWrapper<>();
        w.eq(CtStatusSchemePO::getScope, "GLOBAL").orderByAsc(CtStatusSchemePO::getId).last("limit 1");
        CtStatusSchemePO po = schemeMapper.selectOne(w);
        return po == null ? null : assemble(po.getId());
    }

    @Override
    public StatusScheme loadByProject(Long projectId) {
        return loadByRef("PROJECT", projectId);
    }

    @Override
    public StatusScheme loadByType(String typeCode) {
        // 类型覆盖经 ct_type.status_scheme_id 指向方案
        LambdaQueryWrapper<org.flowengine.oaproject.task.infrastructure.ct.entity.CtTypePO> w =
                new LambdaQueryWrapper<>();
        w.eq(org.flowengine.oaproject.task.infrastructure.ct.entity.CtTypePO::getCode, typeCode);
        org.flowengine.oaproject.task.infrastructure.ct.entity.CtTypePO type = typeMapper.selectOne(w);
        if (type == null || type.getStatusSchemeId() == null) {
            return null;
        }
        return assemble(type.getStatusSchemeId());
    }

    @Override
    public StatusScheme load(Long schemeId) {
        return assemble(schemeId);
    }

    private StatusScheme loadByRef(String scope, Long refId) {
        LambdaQueryWrapper<CtStatusSchemePO> w = new LambdaQueryWrapper<>();
        w.eq(CtStatusSchemePO::getScope, scope).eq(CtStatusSchemePO::getRefId, refId)
                .orderByAsc(CtStatusSchemePO::getId).last("limit 1");
        CtStatusSchemePO po = schemeMapper.selectOne(w);
        return po == null ? null : assemble(po.getId());
    }

    private StatusScheme assemble(Long schemeId) {
        LambdaQueryWrapper<CtStatusPO> sw = new LambdaQueryWrapper<>();
        sw.eq(CtStatusPO::getSchemeId, schemeId).orderByAsc(CtStatusPO::getSortOrder);
        List<CtStatusPO> statuses = statusMapper.selectList(sw);
        if (statuses.isEmpty()) {
            return null;
        }
        StatusScheme scheme = new StatusScheme(schemeId);
        for (CtStatusPO s : statuses) {
            scheme.addStatus(new StatusScheme.StatusDef(
                    s.getCode(), s.getName(), s.getCategory(), s.getColor(),
                    s.getSortOrder() == null ? 0 : s.getSortOrder()));
        }
        LambdaQueryWrapper<CtTransitionPO> tw = new LambdaQueryWrapper<>();
        tw.eq(CtTransitionPO::getSchemeId, schemeId);
        for (CtTransitionPO t : transitionMapper.selectList(tw)) {
            scheme.addTransition(new StatusScheme.TransitionDef(t.getFromCode(), t.getToCode(), t.getGuardJson()));
        }
        return scheme;
    }
}
package org.flowengine.indicator.infrastructure.repository.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import lombok.RequiredArgsConstructor;
import org.flowengine.common.core.utils.StringUtils;
import org.flowengine.indicator.domain.model.IndIndicator;
import org.flowengine.indicator.domain.model.IndPage;
import org.flowengine.indicator.domain.model.IndQuery;
import org.flowengine.indicator.domain.repository.IndIndicatorRepository;
import org.flowengine.indicator.infrastructure.mapper.IndAlertRuleMapper;
import org.flowengine.indicator.infrastructure.mapper.IndHintMapper;
import org.flowengine.indicator.infrastructure.mapper.IndIndicatorMapper;
import org.flowengine.indicator.infrastructure.mapper.IndSceneMapper;
import org.flowengine.indicator.infrastructure.persistence.IndAlertRulePO;
import org.flowengine.indicator.infrastructure.persistence.IndHintPO;
import org.flowengine.indicator.infrastructure.persistence.IndIndicatorPO;
import org.flowengine.indicator.infrastructure.persistence.IndScenePO;
import org.flowengine.indicator.infrastructure.persistence.converter.IndIndicatorConverter;
import org.springframework.stereotype.Repository;

import java.util.List;

/**
 * 20261115-chenweihua
 * 指标字典仓储实现。过滤口径与演示层 matchIndicator 一致；
 * q 用 LOWER(...) LIKE {0} 预编译参数（仓库既有 apply 模式，值走占位符无注入）。
 * 无 sort 时 DB 分页；有 sort 时带上限取回由应用层内存排序（字典量级小，
 * 数字减法/中文 Collator 排序无法用 SQL 表达与前端一致的口径）。
 */
@RequiredArgsConstructor
@Repository
public class IndIndicatorRepositoryImpl implements IndIndicatorRepository {

    private final IndIndicatorMapper mapper;
    private final IndAlertRuleMapper alertRuleMapper;
    private final IndSceneMapper sceneMapper;
    private final IndHintMapper hintMapper;

    private static final String NOT_DELETED = "0";
    /** 内存排序取回上限：字典量级远小于此，兜底防止异常数据撑爆堆 */
    private static final int MAX_FETCH = 10000;

    @Override
    public IndIndicator findById(String id) {
        if (StringUtils.isBlank(id)) {
            return null;
        }
        LambdaQueryWrapper<IndIndicatorPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(IndIndicatorPO::getId, id)
            .eq(IndIndicatorPO::getDelFlag, NOT_DELETED)
            .last("LIMIT 1");
        return IndIndicatorConverter.toDomain(mapper.selectOne(wrapper));
    }

    @Override
    public IndPage<IndIndicator> findPage(IndQuery query) {
        LambdaQueryWrapper<IndIndicatorPO> wrapper = buildFilter(query);
        boolean hasSort = StringUtils.isNotBlank(query.getSort());
        boolean hasPage = query.getPage() != null && query.getPageSize() != null
            && query.getPage() > 0 && query.getPageSize() > 0;
        wrapper.orderByAsc(IndIndicatorPO::getSortNo).orderByAsc(IndIndicatorPO::getId);
        if (!hasSort && hasPage) {
            Page<IndIndicatorPO> poPage = mapper.selectPage(new Page<>(query.getPage(), query.getPageSize()), wrapper);
            return IndPage.of(poPage.getRecords().stream().map(IndIndicatorConverter::toDomain).toList(), poPage.getTotal());
        }
        wrapper.last("LIMIT " + MAX_FETCH);
        List<IndIndicator> list = mapper.selectList(wrapper).stream().map(IndIndicatorConverter::toDomain).toList();
        return IndPage.of(list, list.size());
    }

    @Override
    public List<IndIndicator> findAll() {
        LambdaQueryWrapper<IndIndicatorPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(IndIndicatorPO::getDelFlag, NOT_DELETED)
            .orderByAsc(IndIndicatorPO::getSortNo)
            .orderByAsc(IndIndicatorPO::getId);
        return mapper.selectList(wrapper).stream().map(IndIndicatorConverter::toDomain).toList();
    }

    @Override
    public boolean existsByCode(String code, String excludeId) {
        if (StringUtils.isBlank(code)) {
            return false;
        }
        LambdaQueryWrapper<IndIndicatorPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(IndIndicatorPO::getCode, code)
            .eq(IndIndicatorPO::getDelFlag, NOT_DELETED)
            .ne(StringUtils.isNotBlank(excludeId), IndIndicatorPO::getId, excludeId);
        return mapper.selectCount(wrapper) > 0;
    }

    @Override
    public void insert(IndIndicator ind) {
        IndIndicatorPO po = IndIndicatorConverter.toPO(ind);
        po.setSortNo(nextSortNo());
        po.setDelFlag(NOT_DELETED);
        po.setTenantId(IndWriteSupport.tenantId());
        po.setVersion(0);
        Long userId = IndWriteSupport.userId();
        java.time.LocalDateTime now = IndWriteSupport.now();
        po.setCreateBy(userId);
        po.setCreateTime(now);
        po.setUpdateBy(userId);
        po.setUpdateTime(now);
        mapper.insert(po);
    }

    @Override
    public void update(IndIndicator ind) {
        IndIndicatorPO po = IndIndicatorConverter.toPO(ind);
        po.setUpdateBy(IndWriteSupport.userId());
        po.setUpdateTime(IndWriteSupport.now());
        mapper.updateById(po);
    }

    @Override
    public void updateStatus(String id, String status) {
        IndIndicatorPO po = new IndIndicatorPO();
        po.setId(id);
        po.setStatus(status);
        po.setUpdateBy(IndWriteSupport.userId());
        po.setUpdateTime(IndWriteSupport.now());
        mapper.updateById(po);
    }

    @Override
    public void updateTarget(String id, double target) {
        IndIndicatorPO po = new IndIndicatorPO();
        po.setId(id);
        po.setTarget(java.math.BigDecimal.valueOf(target));
        po.setUpdateBy(IndWriteSupport.userId());
        po.setUpdateTime(IndWriteSupport.now());
        mapper.updateById(po);
    }

    @Override
    public void softDelete(String id) {
        IndIndicatorPO po = new IndIndicatorPO();
        po.setId(id);
        po.setDelFlag(IndWriteSupport.DELETED);
        po.setUpdateBy(IndWriteSupport.userId());
        po.setUpdateTime(IndWriteSupport.now());
        mapper.updateById(po);
    }

    @Override
    public List<String> findDeleteRefs(String id) {
        List<String> refs = new java.util.ArrayList<>();
        Long ruleCount = alertRuleMapper.selectCount(Wrappers.<IndAlertRulePO>lambdaQuery()
            .eq(IndAlertRulePO::getIndicatorId, id)
            .eq(IndAlertRulePO::getDelFlag, NOT_DELETED));
        if (ruleCount != null && ruleCount > 0) {
            refs.add("预警规则");
        }
        // 场景关联指标存 JSON 数组，按带引号的完整 id 匹配（参数化占位符，避免 I01 误命中 I011）
        Long sceneCount = sceneMapper.selectCount(Wrappers.<IndScenePO>lambdaQuery()
            .eq(IndScenePO::getDelFlag, NOT_DELETED)
            .apply("indicators_json LIKE {0}", "%\"" + id + "\"%"));
        if (sceneCount != null && sceneCount > 0) {
            refs.add("场景");
        }
        return refs;
    }

    @Override
    public void saveHint(String indicatorId, String text, Long userId) {
        IndHintPO existing = hintMapper.selectById(indicatorId);
        IndHintPO po = new IndHintPO();
        po.setIndicatorId(indicatorId);
        po.setText(text);
        po.setUpdatedBy(userId);
        po.setUpdatedAt(IndWriteSupport.now());
        if (existing == null) {
            po.setTenantId(IndWriteSupport.tenantId());
            hintMapper.insert(po);
        } else {
            hintMapper.updateById(po);
        }
    }

    /** 新指标排到末尾：取当前最大 sortNo＋1 */
    private int nextSortNo() {
        IndIndicatorPO top = mapper.selectOne(new LambdaQueryWrapper<IndIndicatorPO>()
            .orderByDesc(IndIndicatorPO::getSortNo)
            .last("LIMIT 1"));
        return top != null && top.getSortNo() != null ? top.getSortNo() + 1 : 1;
    }

    private LambdaQueryWrapper<IndIndicatorPO> buildFilter(IndQuery query) {
        LambdaQueryWrapper<IndIndicatorPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(IndIndicatorPO::getDelFlag, NOT_DELETED);
        if (StringUtils.isNotBlank(query.getDomain()) && !"全部".equals(query.getDomain())) {
            wrapper.eq(IndIndicatorPO::getDomain, query.getDomain());
        }
        if (StringUtils.isNotBlank(query.getStatus())) {
            wrapper.eq(IndIndicatorPO::getStatus, query.getStatus());
        }
        if (StringUtils.isNotBlank(query.getMonitorStatus())) {
            wrapper.eq(IndIndicatorPO::getMonitorStatus, query.getMonitorStatus());
        }
        if (StringUtils.isNotBlank(query.getQ())) {
            String kw = "%" + query.getQ().toLowerCase() + "%";
            wrapper.and(w -> w.apply("LOWER(name) LIKE {0}", kw)
                .or().apply("LOWER(code) LIKE {0}", kw)
                .or().apply("LOWER(dept) LIKE {0}", kw));
        }
        return wrapper;
    }
}
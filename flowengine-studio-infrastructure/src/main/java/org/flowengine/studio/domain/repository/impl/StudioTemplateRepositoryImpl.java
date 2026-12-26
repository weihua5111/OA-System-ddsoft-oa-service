package org.flowengine.studio.domain.repository.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import org.flowengine.infrastructure.studio.mapper.StudioTemplateMapper;
import org.flowengine.infrastructure.studio.persistence.StudioTemplatePO;
import org.flowengine.infrastructure.studio.persistence.converter.StudioTemplateConverter;
import org.flowengine.studio.domain.model.entity.StudioTemplate;
import org.flowengine.studio.domain.repository.StudioTemplateRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Repository;

import java.util.List;

/**
 * 20261216-chenweihua-Studio 本地模板仓储实现（DDD Infrastructure 层）。
 */
@Slf4j
@RequiredArgsConstructor
@Repository
public class StudioTemplateRepositoryImpl implements StudioTemplateRepository {

    private final StudioTemplateMapper studioTemplateMapper;

    /** 只列出可用模板：off 是停用态，不进「我的模板」 */
    private static final String ACTIVE = "active";

    @Override
    public List<StudioTemplate> selectList(String scope, String keyword) {
        LambdaQueryWrapper<StudioTemplatePO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(StudioTemplatePO::getStatus, ACTIVE);
        if (scope != null && !scope.isBlank()) {
            wrapper.eq(StudioTemplatePO::getScope, scope);
        }
        if (keyword != null && !keyword.isBlank()) {
            wrapper.like(StudioTemplatePO::getName, escapeLike(keyword.trim()));
        }
        wrapper.orderByDesc(StudioTemplatePO::getCreateTime);
        return StudioTemplateConverter.toDomainList(studioTemplateMapper.selectList(wrapper));
    }

    /**
     * 转义 LIKE 通配符：PostgreSQL 的 LIKE 默认以反斜杠为转义符，
     * 不转义的话用户搜「100%」会匹配到任意以 100 开头的名字。
     */
    private String escapeLike(String keyword) {
        return keyword.replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_");
    }

    @Override
    public List<StudioTemplate> selectByIds(List<Long> ids) {
        if (ids == null || ids.isEmpty()) {
            return List.of();
        }
        LambdaQueryWrapper<StudioTemplatePO> wrapper = new LambdaQueryWrapper<>();
        wrapper.in(StudioTemplatePO::getId, ids);
        return StudioTemplateConverter.toDomainList(studioTemplateMapper.selectList(wrapper));
    }

    @Override
    public int insert(StudioTemplate entity) {
        StudioTemplatePO po = StudioTemplateConverter.toPO(entity);
        int rows = studioTemplateMapper.insert(po);
        // 雪花 ID 由 MP 在 PO 侧生成，必须回写域实体（应用层 insert 后要返回完整模板）
        entity.setId(po.getId());
        return rows;
    }

    @Override
    public int deleteByIds(List<Long> ids) {
        if (ids == null || ids.isEmpty()) {
            return 0;
        }
        LambdaQueryWrapper<StudioTemplatePO> wrapper = new LambdaQueryWrapper<>();
        wrapper.in(StudioTemplatePO::getId, ids);
        int rows = studioTemplateMapper.delete(wrapper);
        log.debug("[StudioTemplate] 物理删除 {} 条模板, IDs={}", rows, ids);
        return rows;
    }
}

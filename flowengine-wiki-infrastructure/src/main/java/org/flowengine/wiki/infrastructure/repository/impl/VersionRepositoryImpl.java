package org.flowengine.wiki.infrastructure.repository.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import lombok.RequiredArgsConstructor;
import org.flowengine.wiki.domain.entity.WikiVersion;
import org.flowengine.wiki.domain.repository.VersionRepository;
import org.flowengine.wiki.infrastructure.mapper.WikiVersionMapper;
import org.flowengine.wiki.infrastructure.persistence.WikiVersionPO;
import org.springframework.stereotype.Repository;

import java.util.List;

/**
 * 版本仓储实现。
 * 20261127-chenweihua：只追加不改写——版本快照是历史事实，任何 update 都是审计事故。
 */
@RequiredArgsConstructor
@Repository
public class VersionRepositoryImpl implements VersionRepository {

    private final WikiVersionMapper mapper;

    private static final String NOT_DELETED = "0";

    @Override
    public List<WikiVersion> selectByArticleId(Long articleId) {
        if (articleId == null) {
            return List.of();
        }
        LambdaQueryWrapper<WikiVersionPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(WikiVersionPO::getArticleId, articleId)
                .eq(WikiVersionPO::getDelFlag, NOT_DELETED)
                .orderByDesc(WikiVersionPO::getVersionNo);
        return mapper.selectList(wrapper).stream().map(this::toDomain).toList();
    }

    @Override
    public WikiVersion selectByNo(Long articleId, Integer versionNo) {
        if (articleId == null || versionNo == null) {
            return null;
        }
        LambdaQueryWrapper<WikiVersionPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(WikiVersionPO::getArticleId, articleId)
                .eq(WikiVersionPO::getVersionNo, versionNo)
                .eq(WikiVersionPO::getDelFlag, NOT_DELETED)
                .last("LIMIT 1");
        return toDomain(mapper.selectOne(wrapper));
    }

    @Override
    public int insert(WikiVersion version) {
        WikiVersionPO po = toPO(version);
        int rows = mapper.insert(po);
        version.setId(po.getId());
        return rows;
    }

    private WikiVersion toDomain(WikiVersionPO po) {
        if (po == null) {
            return null;
        }
        WikiVersion v = new WikiVersion();
        v.setId(po.getId());
        v.setArticleId(po.getArticleId());
        v.setVersionNo(po.getVersionNo());
        v.setTitle(po.getTitle());
        v.setSummary(po.getSummary());
        v.setContent(po.getContent());
        v.setChangeNote(po.getChangeNote());
        v.setEditorId(po.getEditorId());
        v.setTenantId(po.getTenantId());
        v.setDelFlag(po.getDelFlag());
        v.setCreateBy(po.getCreateBy());
        v.setCreateTime(po.getCreateTime());
        v.setUpdateBy(po.getUpdateBy());
        v.setUpdateTime(po.getUpdateTime());
        return v;
    }

    private WikiVersionPO toPO(WikiVersion v) {
        WikiVersionPO po = new WikiVersionPO();
        po.setId(v.getId());
        po.setArticleId(v.getArticleId());
        po.setVersionNo(v.getVersionNo());
        po.setTitle(v.getTitle());
        po.setSummary(v.getSummary());
        po.setContent(v.getContent());
        po.setChangeNote(v.getChangeNote());
        po.setEditorId(v.getEditorId());
        po.setTenantId(v.getTenantId());
        po.setDelFlag(v.getDelFlag());
        po.setCreateBy(v.getCreateBy());
        po.setCreateTime(v.getCreateTime());
        po.setUpdateBy(v.getUpdateBy());
        po.setUpdateTime(v.getUpdateTime());
        return po;
    }
}

package org.flowengine.form.infrastructure.repository;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.form.domain.model.aggregate.AppQuickly;
import org.flowengine.form.domain.repository.AppQuicklyRepository;
import org.flowengine.form.infrastructure.mapper.AppQuicklyMapper;
import org.flowengine.infrastructure.form.persistence.AppQuicklyPO;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.stream.Collectors;

/**
 * 快捷应用仓储实现
 *
 * @author 陈伟华
 */
@Slf4j
@Repository
@RequiredArgsConstructor
public class AppQuicklyRepositoryImpl implements AppQuicklyRepository {

    private final AppQuicklyMapper appQuicklyMapper;

    @Override
    public List<AppQuickly> findAll() {
        return appQuicklyMapper.selectAll().stream()
                .map(this::convertToDomain)
                .collect(Collectors.toList());
    }

    @Override
    public List<AppQuickly> findByUserId(String userId) {
        return appQuicklyMapper.selectByUserId(userId).stream()
                .map(this::convertToDomain)
                .collect(Collectors.toList());
    }

    @Override
    public int deleteAllByUserId(String userId) {
        return appQuicklyMapper.deleteAllByUserId(userId);
    }

    @Override
    public int deleteByUserIdAndAppId(String userId, String appId) {
        return appQuicklyMapper.deleteByUserIdAndAppId(userId, appId);
    }

    @Override
    public int countByUserIdAndAppId(String userId, String appId) {
        return appQuicklyMapper.countByUserIdAndAppId(userId, appId);
    }

    @Override
    public AppQuickly save(AppQuickly quickly) {
        if (quickly.getId() == null || quickly.getId().isEmpty()) {
            quickly.setId(java.util.UUID.randomUUID().toString());
        }
        AppQuicklyPO po = convertToPO(quickly);
        if (po.getId() != null && !po.getId().isEmpty()) {
            appQuicklyMapper.updateById(po);
        } else {
            appQuicklyMapper.insert(po);
        }
        quickly.setId(po.getId());
        return quickly;
    }

    private AppQuickly convertToDomain(AppQuicklyPO po) {
        AppQuickly quickly = new AppQuickly();
        quickly.setId(po.getId());
        quickly.setTitle(po.getTitle());
        quickly.setAppList(po.getAppList());
        quickly.setImg(po.getImg());
        quickly.setSortNo(po.getSortNo());
        quickly.setStatus(po.getStatus());
        quickly.setCreateBy(po.getCreateBy());
        quickly.setCreateTime(po.getCreateTime());
        quickly.setUpdateBy(po.getUpdateBy());
        quickly.setUpdateTime(po.getUpdateTime());
        quickly.setDelFlag(po.getDelFlag() != null ? (po.getDelFlag() ? 1 : 0) : 0);
        return quickly;
    }

    private AppQuicklyPO convertToPO(AppQuickly domain) {
        AppQuicklyPO po = new AppQuicklyPO();
        po.setId(domain.getId());
        po.setTitle(domain.getTitle());
        po.setAppList(domain.getAppList());
        po.setImg(domain.getImg());
        po.setSortNo(domain.getSortNo());
        po.setStatus(domain.getStatus());
        po.setCreateBy(domain.getCreateBy());
        po.setCreateTime(domain.getCreateTime());
        po.setUpdateBy(domain.getUpdateBy());
        po.setUpdateTime(domain.getUpdateTime());
        po.setDelFlag(domain.getDelFlag() != null ? (domain.getDelFlag() == 1) : false);
        return po;
    }
}

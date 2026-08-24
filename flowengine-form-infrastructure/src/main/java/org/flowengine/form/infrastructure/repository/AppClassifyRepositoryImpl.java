package org.flowengine.form.infrastructure.repository;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.form.domain.model.aggregate.AppClassify;
import org.flowengine.form.domain.repository.AppClassifyRepository;
import org.flowengine.form.infrastructure.mapper.AppClassifyMapper;
import org.flowengine.infrastructure.form.persistence.AppClassifyPO;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * 应用分类仓储实现
 *
 * @author 陈伟华
 */
@Slf4j
@Repository
@RequiredArgsConstructor
public class AppClassifyRepositoryImpl implements AppClassifyRepository {

    private final AppClassifyMapper appClassifyMapper;

    @Override
    public AppClassify findById(String id) {
        AppClassifyPO po = appClassifyMapper.selectById(id);
        return po != null ? convertToDomain(po) : null;
    }

    @Override
    public List<AppClassify> findAll() {
        return appClassifyMapper.selectAll().stream()
                .map(this::convertToDomain)
                .collect(Collectors.toList());
    }

    @Override
    public List<AppClassify> findByParentId(String parentId) {
        return appClassifyMapper.selectByParentId(parentId).stream()
                .map(this::convertToDomain)
                .collect(Collectors.toList());
    }

    @Override
    public List<AppClassify> findByIds(List<String> ids) {
        return appClassifyMapper.selectByIds(ids).stream()
                .map(this::convertToDomain)
                .collect(Collectors.toList());
    }

    @Override
    public List<AppClassify> findAllForTree() {
        return appClassifyMapper.selectAllForTree().stream()
                .map(this::convertToDomain)
                .collect(Collectors.toList());
    }

    @Override
    public long countByParentId(String parentId) {
        return appClassifyMapper.countByParentId(parentId);
    }

    @Override
    public AppClassify save(AppClassify classify) {
        if (classify.getId() == null || classify.getId().isEmpty()) {
            classify.setId(java.util.UUID.randomUUID().toString());
        }
        AppClassifyPO po = convertToPO(classify);
        if (appClassifyMapper.selectById(po.getId()) != null) {
            appClassifyMapper.updateById(po);
        } else {
            appClassifyMapper.insert(po);
        }
        classify.setId(po.getId());
        return classify;
    }

    @Override
    public void deleteById(String id) {
        AppClassifyPO po = appClassifyMapper.selectById(id);
        if (po != null) {
            po.setDelFlag(true);
            appClassifyMapper.updateById(po);
        }
    }

    @Override
    public List<Map<String, Object>> findPermissionsByClassifyId(String classifyId) {
        throw new UnsupportedOperationException("请使用 AppClassifyPermissionRepositoryImpl.findPermissionsByClassifyId()");
    }

    @Override
    public void deletePermissionsByClassifyId(String classifyId) {
        throw new UnsupportedOperationException("请使用 AppClassifyPermissionRepositoryImpl.deletePermissionsByClassifyId()");
    }

    @Override
    public void insertPermissions(List<Map<String, Object>> permissions) {
        throw new UnsupportedOperationException("请使用 AppClassifyPermissionRepositoryImpl.insertPermissions()");
    }

    private AppClassify convertToDomain(AppClassifyPO po) {
        AppClassify classify = new AppClassify();
        classify.setId(po.getId());
        classify.setGroupName(po.getGroupName());
        classify.setParentId(po.getParentId());
        classify.setIcon(po.getIcon());
        classify.setAppIcon(po.getAppIcon());
        classify.setDisplayDiagram(po.getDisplayDiagram());
        classify.setBackgroundImage(po.getBackgroundImage());
        classify.setSort(po.getSort());
        classify.setTopping(po.getTopping());
        classify.setListStyle(po.getListStyle());
        classify.setPcShow(po.getPcShow());
        classify.setAppShow(po.getAppShow());
        classify.setBriefIntroduction(po.getBriefIntroduction());
        classify.setTitleColour(po.getTitleColour());
        classify.setBriefIntroductionColour(po.getBriefIntroductionColour());
        classify.setAgencyWork(po.getAgencyWork());
        classify.setWorkDone(po.getWorkDone());
        classify.setGroupParameter(po.getGroupParameter());
        classify.setTitle(po.getTitle());
        classify.setCreateBy(po.getCreateBy());
        classify.setCreateTime(po.getCreateTime());
        classify.setUpdateBy(po.getUpdateBy());
        classify.setUpdateTime(po.getUpdateTime());
        classify.setDelFlag(po.getDelFlag() != null ? (po.getDelFlag() ? 1 : 0) : 0);
        classify.setRemark(po.getRemark());
        return classify;
    }

    private AppClassifyPO convertToPO(AppClassify domain) {
        AppClassifyPO po = new AppClassifyPO();
        po.setId(domain.getId());
        po.setGroupName(domain.getGroupName());
        po.setParentId(domain.getParentId());
        po.setIcon(domain.getIcon());
        po.setAppIcon(domain.getAppIcon());
        po.setDisplayDiagram(domain.getDisplayDiagram());
        po.setBackgroundImage(domain.getBackgroundImage());
        po.setSort(domain.getSort());
        po.setTopping(domain.getTopping());
        po.setListStyle(domain.getListStyle());
        po.setPcShow(domain.getPcShow());
        po.setAppShow(domain.getAppShow());
        po.setBriefIntroduction(domain.getBriefIntroduction());
        po.setTitleColour(domain.getTitleColour());
        po.setBriefIntroductionColour(domain.getBriefIntroductionColour());
        po.setAgencyWork(domain.getAgencyWork());
        po.setWorkDone(domain.getWorkDone());
        po.setGroupParameter(domain.getGroupParameter());
        po.setTitle(domain.getTitle());
        po.setCreateBy(domain.getCreateBy());
        po.setCreateTime(domain.getCreateTime());
        po.setUpdateBy(domain.getUpdateBy());
        po.setUpdateTime(domain.getUpdateTime());
        po.setDelFlag(domain.getDelFlag() != null ? (domain.getDelFlag() == 1) : false);
        po.setRemark(domain.getRemark());
        return po;
    }
}

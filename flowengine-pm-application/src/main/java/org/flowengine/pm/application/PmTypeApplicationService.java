package org.flowengine.pm.application;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import lombok.RequiredArgsConstructor;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.common.core.utils.StringUtils;
import org.flowengine.common.satoken.utils.LoginHelper;
import org.flowengine.pm.application.support.PmActivityRecorder;
import org.flowengine.pm.application.support.PmConfigs;
import org.flowengine.pm.domain.model.entity.PmProjectType;
import org.flowengine.pm.domain.repository.PmProjectTypeRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 项目类型模板应用服务（20261127-chenweihua）
 * <p>
 * 类型聚合六份配置；发布 version+1；建项拷贝实例化锁版本（见 PmProjectApplicationService）。
 */
@Service
@RequiredArgsConstructor
public class PmTypeApplicationService {

    private static final int MAX_PAGE_SIZE = 1000;

    private final PmProjectTypeRepository typeRepository;
    private final PmActivityRecorder activityRecorder;

    public List<PmProjectType> list(String name, String status) {
        LambdaQueryWrapper<PmProjectType> w = new LambdaQueryWrapper<>();
        // 列表不带 config_json 大字段
        w.select(PmProjectType::getId, PmProjectType::getTypeCode, PmProjectType::getName,
                PmProjectType::getIcon, PmProjectType::getDescription, PmProjectType::getVersion,
                PmProjectType::getStatus, PmProjectType::getIsBuiltin, PmProjectType::getCreateTime);
        w.like(StringUtils.isNotBlank(name), PmProjectType::getName, name);
        w.eq(StringUtils.isNotBlank(status), PmProjectType::getStatus, status);
        w.orderByDesc(PmProjectType::getIsBuiltin).orderByAsc(PmProjectType::getCreateTime);
        return typeRepository.selectList(w);
    }

    public PmProjectType get(Long id) {
        PmProjectType t = typeRepository.selectById(id);
        if (t == null) {
            throw new ServiceException("项目类型不存在或已被删除");
        }
        return t;
    }

    @Transactional(rollbackFor = Exception.class)
    public Long insert(PmProjectType entity) {
        if (StringUtils.isBlank(entity.getTypeCode()) || StringUtils.isBlank(entity.getName())) {
            throw new ServiceException("类型编码与名称不能为空");
        }
        if (entity.getTypeCode().length() > 8) {
            throw new ServiceException("类型编码最多 8 个字符");
        }
        LambdaQueryWrapper<PmProjectType> w = new LambdaQueryWrapper<>();
        w.eq(PmProjectType::getTypeCode, entity.getTypeCode());
        if (typeRepository.selectCount(w) > 0) {
            throw new ServiceException("类型编码已存在：" + entity.getTypeCode());
        }
        PmConfigs.parse(entity.getConfigJson());
        entity.setVersion(1);
        entity.setStatus("0");
        entity.setIsBuiltin("0");
        entity.setTenantId(LoginHelper.getTenantId());
        entity.setCreateBy(LoginHelper.getUserIdStr());
        entity.setCreateTime(LocalDateTime.now());
        entity.setDelFlag("0");
        typeRepository.insert(entity);
        return entity.getId();
    }

    @Transactional(rollbackFor = Exception.class)
    public Integer update(PmProjectType entity) {
        PmProjectType existing = get(entity.getId());
        if (entity.getConfigJson() != null) {
            PmConfigs.parse(entity.getConfigJson());
        }
        PmProjectType patch = new PmProjectType();
        patch.setId(existing.getId());
        patch.setName(entity.getName());
        patch.setIcon(entity.getIcon());
        patch.setDescription(entity.getDescription());
        patch.setConfigJson(entity.getConfigJson());
        patch.setStatus(entity.getStatus());
        patch.setUpdateBy(LoginHelper.getUserIdStr());
        patch.setUpdateTime(LocalDateTime.now());
        int rows = typeRepository.updateWithVersion(patch, entity.getVersion());
        if (rows == 0) {
            if (entity.getVersion() != null) {
                throw new ServiceException("类型已被其他人修改，请重新加载后再保存", 409);
            }
            throw new ServiceException("项目类型不存在或已被删除");
        }
        return (existing.getVersion() == null ? 1 : existing.getVersion()) + 1;
    }

    /** 发布：version+1，只影响此后新建项目（存量项目锁定建项时版本） */
    @Transactional(rollbackFor = Exception.class)
    public Integer publish(Long id) {
        PmProjectType existing = get(id);
        PmProjectType patch = new PmProjectType();
        patch.setId(id);
        patch.setUpdateBy(LoginHelper.getUserIdStr());
        patch.setUpdateTime(LocalDateTime.now());
        int rows = typeRepository.updateWithVersion(patch, existing.getVersion());
        if (rows == 0) {
            throw new ServiceException("类型已被其他人修改，请刷新后重试", 409);
        }
        return existing.getVersion() + 1;
    }

    @Transactional(rollbackFor = Exception.class)
    public void delete(List<Long> ids) {
        if (ids == null || ids.isEmpty()) {
            throw new ServiceException("请选择要删除的类型");
        }
        for (PmProjectType t : typeRepository.selectByIds(ids)) {
            if ("1".equals(t.getIsBuiltin())) {
                throw new ServiceException("内置类型不可删除：" + t.getName());
            }
        }
        typeRepository.deleteByIds(ids);
    }
}
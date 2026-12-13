package org.flowengine.notice.domain.repository.sys.impl;

import lombok.RequiredArgsConstructor;
import org.flowengine.infrastructure.notice.mapper.SysNoticeModuleMapper;
import org.flowengine.infrastructure.notice.persistence.SysNoticeModulePO;
import org.flowengine.infrastructure.notice.persistence.converter.SysNoticeModuleConverter;
import org.flowengine.notice.domain.model.entity.SysNoticeModule;
import org.flowengine.notice.domain.repository.sys.SysModuleRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Repository;

import java.util.List;

/**
 * 系统通知模块仓储实现（DDD Infrastructure 层）
 * <p>
 * 实现 SysModuleRepository 接口，委托 SysNoticeModuleMapper 操作数据库。
 *
 */
@Repository
@RequiredArgsConstructor
public class SysModuleRepositoryImpl implements SysModuleRepository {

    private static final Logger log = LoggerFactory.getLogger(SysModuleRepositoryImpl.class);

    private final SysNoticeModuleMapper moduleMapper;

    @Override
    public List<SysNoticeModule> findList(String optionType) {
        return moduleMapper.findList(optionType);
    }

    @Override
    public boolean isExists(String name, String code, String optionType) {
        return moduleMapper.isExists(name, code, optionType);
    }

    @Override
    public SysNoticeModule findById(String id) {
        return SysNoticeModuleConverter.toDomain(moduleMapper.selectById(id));
    }

    @Override
    public void insert(SysNoticeModule module) {
        SysNoticeModulePO po = SysNoticeModuleConverter.toPO(module);
        moduleMapper.insert(po);
        // 主键回填与审计填充原先直接作用于实体实例，重挂钩 PO 后逐字段回填保持「insert 后即读」语义
        SysNoticeModuleConverter.copyBackToDomain(po, module);
        log.debug("系统通知模块已保存: id={}, name={}", module.getId(), module.getName());
    }

    @Override
    public void updateById(SysNoticeModule module) {
        SysNoticeModulePO po = SysNoticeModuleConverter.toPO(module);
        moduleMapper.updateById(po);
        SysNoticeModuleConverter.copyBackToDomain(po, module);
        log.debug("系统通知模块已更新: id={}", module.getId());
    }

    @Override
    public void deleteById(String id) {
        moduleMapper.deleteById(id);
        log.debug("系统通知模块已删除: id={}", id);
    }
}

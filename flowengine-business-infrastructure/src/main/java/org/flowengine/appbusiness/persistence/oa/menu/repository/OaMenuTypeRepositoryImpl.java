package org.flowengine.appbusiness.persistence.oa.menu.repository;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.domain.model.oa.menu.aggregate.OaMenuType;
import org.flowengine.domain.repository.oa.menu.OaMenuTypeRepository;
import org.flowengine.appbusiness.persistence.oa.menu.converter.OaMenuTypeConverter;
import org.flowengine.appbusiness.persistence.oa.menu.mapper.OaMenuTypeMapper;
import org.flowengine.appbusiness.persistence.oa.menu.po.OaMenuTypePO;
import org.springframework.stereotype.Repository;

import java.util.Collections;
import java.util.List;
import java.util.Optional;

/**
 * OA菜单类型仓储实现
 * 已从 flowengine-application 迁移至 flowengine-business-infrastructure
 *
 * @author ChenWeihua
 */
@Slf4j
@Repository("businessOaMenuTypeRepositoryImpl")
@RequiredArgsConstructor
public class OaMenuTypeRepositoryImpl implements OaMenuTypeRepository {

    private final OaMenuTypeMapper menuTypeMapper;
    private final OaMenuTypeConverter menuTypeConverter;

    @Override
    public Optional<OaMenuType> findById(Long id) {
        if (id == null) {
            return Optional.empty();
        }
        OaMenuTypePO po = menuTypeMapper.selectById(id);
        return Optional.ofNullable(po).map(menuTypeConverter::toDomain);
    }

    @Override
    public Optional<OaMenuType> findByTypeCode(String typeCode) {
        if (typeCode == null || typeCode.isEmpty()) {
            return Optional.empty();
        }
        OaMenuTypePO po = menuTypeMapper.selectByTypeCode(typeCode);
        return Optional.ofNullable(po).map(menuTypeConverter::toDomain);
    }

    @Override
    public List<OaMenuType> findAll() {
        List<OaMenuTypePO> pos = menuTypeMapper.selectList(null);
        return menuTypeConverter.toDomainList(pos);
    }

    @Override
    public Optional<OaMenuType> findDefault() {
        OaMenuTypePO po = menuTypeMapper.selectDefault();
        return Optional.ofNullable(po).map(menuTypeConverter::toDomain);
    }

    @Override
    public OaMenuType save(OaMenuType menuType) {
        if (menuType == null) {
            throw new IllegalArgumentException("菜单类型不能为空");
        }

        OaMenuTypePO po = menuTypeConverter.toPo(menuType);

        if (menuType.getTypeId() == null) {
            menuTypeMapper.insert(po);
            menuType.setTypeId(po.getTypeId());
            log.debug("新增菜单类型: typeId={}, typeName={}", po.getTypeId(), po.getTypeName());
        } else {
            menuTypeMapper.updateById(po);
            log.debug("更新菜单类型: typeId={}, typeName={}", po.getTypeId(), po.getTypeName());
        }

        return menuType;
    }

    @Override
    public void deleteById(Long id) {
        if (id == null) {
            return;
        }
        menuTypeMapper.deleteById(id);
        log.debug("删除菜单类型: typeId={}", id);
    }

    @Override
    public void clearAllDefault() {
        menuTypeMapper.clearAllDefault();
        log.debug("清除所有菜单类型的默认标记");
    }

    @Override
    public void setAsDefault(Long id) {
        if (id == null) {
            return;
        }
        menuTypeMapper.setAsDefault(id);
        log.debug("设置菜单类型为默认: typeId={}", id);
    }
}


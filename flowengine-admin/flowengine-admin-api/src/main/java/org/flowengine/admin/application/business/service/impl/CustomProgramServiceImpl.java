package org.flowengine.admin.application.business.service.impl;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.admin.application.business.service.CustomProgramService;
import org.flowengine.admin.domain.model.business.entity.CustomProgram;
import org.flowengine.admin.infrastructure.business.mapper.CustomProgramMapper;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

/**
 * 自定义应用服务实现
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class CustomProgramServiceImpl implements CustomProgramService {

    private final CustomProgramMapper customProgramMapper;

    @Override
    public List<CustomProgram> list() {
        return customProgramMapper.selectAll();
    }

    @Override
    public List<CustomProgram> listVisible() {
        return customProgramMapper.selectVisible();
    }

    @Override
    public List<CustomProgram> listByType(String appType) {
        return customProgramMapper.selectByAppType(appType);
    }

    @Override
    public List<CustomProgram> listByGroup(String groupName) {
        return customProgramMapper.selectByGroupName(groupName);
    }

    @Override
    public CustomProgram getById(Long id) {
        return customProgramMapper.selectById(id);
    }

    @Override
    public CustomProgram getByCode(String code) {
        return customProgramMapper.selectByCode(code);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean save(CustomProgram entity) {
        if (entity.getId() != null) {
            return customProgramMapper.updateById(entity) > 0;
        } else {
            return customProgramMapper.insert(entity) > 0;
        }
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean deleteById(Long id) {
        return customProgramMapper.deleteById(id) > 0;
    }
}

package org.flowengine.admin.application.business.service.impl;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.admin.application.business.service.SysPersonnelService;
import org.flowengine.admin.domain.model.business.entity.SysPersonnel;
import org.flowengine.admin.infrastructure.business.mapper.SysPersonnelMapper;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Slf4j
@Service
@RequiredArgsConstructor
public class SysPersonnelServiceImpl implements SysPersonnelService {

    private final SysPersonnelMapper personnelMapper;

    @Override
    public List<SysPersonnel> list() {
        return personnelMapper.selectAll();
    }

    @Override
    public List<SysPersonnel> listByYearMonth(String year, String month) {
        return personnelMapper.selectByYearMonth(year, month);
    }

    @Override
    public SysPersonnel getById(Long id) {
        return personnelMapper.selectById(id);
    }

    @Override
    @Transactional
    public boolean save(SysPersonnel personnel) {
        if (personnel.getId() == null) {
            return personnelMapper.insert(personnel) > 0;
        }
        return personnelMapper.updateById(personnel) > 0;
    }

    @Override
    @Transactional
    public boolean update(SysPersonnel personnel) {
        return personnelMapper.updateById(personnel) > 0;
    }

    @Override
    @Transactional
    public boolean deleteById(Long id) {
        return personnelMapper.deleteById(id) > 0;
    }

    @Override
    @Transactional
    public boolean publish(Long id) {
        SysPersonnel p = personnelMapper.selectById(id);
        if (p != null) {
            p.setState("1");
            return personnelMapper.updateById(p) > 0;
        }
        return false;
    }

    @Override
    @Transactional
    public boolean publishBatch(List<Long> ids) {
        for (Long id : ids) {
            publish(id);
        }
        return true;
    }
}

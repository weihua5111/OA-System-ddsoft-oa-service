package org.flowengine.admin.application.business.service;

import org.flowengine.admin.domain.model.business.entity.SysPersonnel;

import java.util.List;

public interface SysPersonnelService {

    List<SysPersonnel> list();

    List<SysPersonnel> listByYearMonth(String year, String month);

    SysPersonnel getById(Long id);

    boolean save(SysPersonnel personnel);

    boolean update(SysPersonnel personnel);

    boolean deleteById(Long id);

    boolean publish(Long id);

    boolean publishBatch(List<Long> ids);
}

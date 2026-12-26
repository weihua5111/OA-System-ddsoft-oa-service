package org.flowengine.audit.domain.repository;

import org.flowengine.audit.domain.model.entity.StdHandbook;
import org.flowengine.audit.domain.model.query.PageData;
import org.flowengine.audit.domain.model.query.StdHandbookQuery;

import java.util.List;

/**
 * 内控手册版本仓储端口。
 */
public interface StdHandbookRepository {

    PageData<StdHandbook> page(StdHandbookQuery query);

    StdHandbook findById(String id);

    StdHandbook findByYearVersion(Integer year, Integer versionNo);

    void insert(StdHandbook handbook);

    void update(StdHandbook handbook);

    List<StdHandbook> listVersions();

    long countItems(String handbookId);
}

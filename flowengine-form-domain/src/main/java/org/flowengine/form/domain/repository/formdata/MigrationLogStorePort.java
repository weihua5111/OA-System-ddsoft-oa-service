package org.flowengine.form.domain.repository.formdata;

import org.flowengine.form.domain.model.formdata.MigrationLog;

/**
 * 迁移日志仓储端口。
 */
public interface MigrationLogStorePort {

    MigrationLog create();

    int insert(MigrationLog entity);
}

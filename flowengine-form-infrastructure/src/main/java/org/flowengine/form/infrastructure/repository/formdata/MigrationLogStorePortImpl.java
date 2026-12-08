package org.flowengine.form.infrastructure.repository.formdata;

import com.baomidou.mybatisplus.core.conditions.Wrapper;
import lombok.RequiredArgsConstructor;
import org.flowengine.form.domain.model.formdata.MigrationLog;
import org.flowengine.form.domain.repository.formdata.MigrationLogStorePort;
import org.flowengine.form.infrastructure.persistence.po.FrmMigrationLogPO;
import org.flowengine.form.infrastructure.mapper.FrmMigrationLogMapper;
import org.springframework.stereotype.Repository;

import java.util.List;

/**
 * MigrationLog 持久化适配器，向应用层只暴露 domain 端口。
 */
@Repository
@RequiredArgsConstructor
public class MigrationLogStorePortImpl implements MigrationLogStorePort {

    private final FrmMigrationLogMapper mapper;

    @Override
    public MigrationLog create() { return new FrmMigrationLogPO(); }

    @Override
    public int insert(MigrationLog entity) {
        return mapper.insert((FrmMigrationLogPO) entity);
    }
}

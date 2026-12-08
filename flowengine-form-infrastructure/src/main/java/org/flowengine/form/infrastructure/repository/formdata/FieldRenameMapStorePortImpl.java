package org.flowengine.form.infrastructure.repository.formdata;

import com.baomidou.mybatisplus.core.conditions.Wrapper;
import lombok.RequiredArgsConstructor;
import org.flowengine.form.domain.model.formdata.FieldRenameMap;
import org.flowengine.form.domain.repository.formdata.FieldRenameMapStorePort;
import org.flowengine.form.infrastructure.persistence.po.FrmFieldRenameMapPO;
import org.flowengine.form.infrastructure.mapper.FrmFieldRenameMapMapper;
import org.springframework.stereotype.Repository;

import java.util.List;

/**
 * FieldRenameMap 持久化适配器，向应用层只暴露 domain 端口。
 */
@Repository
@RequiredArgsConstructor
public class FieldRenameMapStorePortImpl implements FieldRenameMapStorePort {

    private final FrmFieldRenameMapMapper mapper;

    @Override
    public FieldRenameMap create() { return new FrmFieldRenameMapPO(); }

    @Override
    @SuppressWarnings("unchecked")
    public List<FieldRenameMap> selectList(Wrapper<FieldRenameMap> wrapper) {
        return (List<FieldRenameMap>) (List<?>) mapper.selectList((Wrapper<FrmFieldRenameMapPO>) (Wrapper<?>) wrapper);
    }

    @Override
    @SuppressWarnings("unchecked")
    public FieldRenameMap selectOne(Wrapper<FieldRenameMap> wrapper) {
        return mapper.selectOne((Wrapper<FrmFieldRenameMapPO>) (Wrapper<?>) wrapper);
    }

    @Override
    public int insert(FieldRenameMap entity) {
        return mapper.insert((FrmFieldRenameMapPO) entity);
    }

    @Override
    @SuppressWarnings("unchecked")
    public int delete(Wrapper<FieldRenameMap> wrapper) {
        return mapper.delete((Wrapper<FrmFieldRenameMapPO>) (Wrapper<?>) wrapper);
    }
}

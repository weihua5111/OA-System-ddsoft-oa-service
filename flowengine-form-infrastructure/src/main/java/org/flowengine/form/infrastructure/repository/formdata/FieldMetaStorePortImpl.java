package org.flowengine.form.infrastructure.repository.formdata;

import com.baomidou.mybatisplus.core.conditions.Wrapper;
import lombok.RequiredArgsConstructor;
import org.flowengine.form.domain.model.formdata.FieldMeta;
import org.flowengine.form.domain.repository.formdata.FieldMetaStorePort;
import org.flowengine.form.infrastructure.persistence.po.FrmFieldMetaPO;
import org.flowengine.form.infrastructure.mapper.FrmFieldMetaMapper;
import org.springframework.stereotype.Repository;

import java.util.List;

/**
 * FieldMeta 持久化适配器，向应用层只暴露 domain 端口。
 */
@Repository
@RequiredArgsConstructor
public class FieldMetaStorePortImpl implements FieldMetaStorePort {

    private final FrmFieldMetaMapper mapper;

    @Override
    public FieldMeta create() { return new FrmFieldMetaPO(); }

    @Override
    @SuppressWarnings("unchecked")
    public List<FieldMeta> selectList(Wrapper<FieldMeta> wrapper) {
        return (List<FieldMeta>) (List<?>) mapper.selectList((Wrapper<FrmFieldMetaPO>) (Wrapper<?>) wrapper);
    }

    @Override
    public int insert(FieldMeta entity) {
        return mapper.insert((FrmFieldMetaPO) entity);
    }
}

package org.flowengine.form.infrastructure.repository.formdata;

import com.baomidou.mybatisplus.core.conditions.Wrapper;
import lombok.RequiredArgsConstructor;
import org.flowengine.form.domain.model.formdata.PhysicalTable;
import org.flowengine.form.domain.repository.formdata.PhysicalTableStorePort;
import org.flowengine.form.infrastructure.persistence.po.FrmPhysicalTablePO;
import org.flowengine.form.infrastructure.mapper.FrmPhysicalTableMapper;
import org.springframework.stereotype.Repository;

import java.util.List;

/**
 * PhysicalTable 持久化适配器，向应用层只暴露 domain 端口。
 */
@Repository
@RequiredArgsConstructor
public class PhysicalTableStorePortImpl implements PhysicalTableStorePort {

    private final FrmPhysicalTableMapper mapper;

    @Override
    public PhysicalTable create() { return new FrmPhysicalTablePO(); }

    @Override
    @SuppressWarnings("unchecked")
    public PhysicalTable selectOne(Wrapper<PhysicalTable> wrapper) {
        return mapper.selectOne((Wrapper<FrmPhysicalTablePO>) (Wrapper<?>) wrapper);
    }

    @Override
    @SuppressWarnings("unchecked")
    public List<PhysicalTable> selectList(Wrapper<PhysicalTable> wrapper) {
        return (List<PhysicalTable>) (List<?>) mapper.selectList((Wrapper<FrmPhysicalTablePO>) (Wrapper<?>) wrapper);
    }

    @Override
    public PhysicalTable selectByFormKeyVersion(String formKey, Integer formVersion) {
        return mapper.selectByFormKeyVersion(formKey, formVersion);
    }

    @Override
    public int insertWithJsonb(PhysicalTable entity) {
        return mapper.insertWithJsonb((FrmPhysicalTablePO) entity);
    }

    @Override
    public int updateById(PhysicalTable entity) {
        return mapper.updateById((FrmPhysicalTablePO) entity);
    }

    @Override
    public int updateByPrimaryKeyWithJsonb(PhysicalTable entity) {
        return mapper.updateByPrimaryKeyWithJsonb((FrmPhysicalTablePO) entity);
    }
}

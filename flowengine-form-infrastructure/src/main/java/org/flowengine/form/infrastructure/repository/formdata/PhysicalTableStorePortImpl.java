package org.flowengine.form.infrastructure.repository.formdata;

import com.baomidou.mybatisplus.core.conditions.Wrapper;
import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import lombok.RequiredArgsConstructor;
import org.flowengine.form.domain.model.formdata.PhysicalTable;
import org.flowengine.form.domain.repository.formdata.PhysicalTableStorePort;
import org.flowengine.form.infrastructure.persistence.po.FrmPhysicalTablePO;
import org.flowengine.form.infrastructure.mapper.FrmPhysicalTableMapper;
import org.springframework.stereotype.Repository;

import java.util.List;

/**
 * PhysicalTable 持久化适配器，向应用层只暴露 domain 端口。
 *
 * <p>M4 F3 批：条件序列在此逐字复刻原 application 侧 QueryWrapper
 * （含原 selectList(null) 的全量口径），查询逻辑零改动。
 */
@Repository
@RequiredArgsConstructor
public class PhysicalTableStorePortImpl implements PhysicalTableStorePort {

    private final FrmPhysicalTableMapper mapper;

    @Override
    public PhysicalTable create() { return new FrmPhysicalTablePO(); }

    @Override
    public PhysicalTable selectByFormKeyAndVersion(String formKey, Integer formVersion) {
        return mapper.selectOne(new QueryWrapper<FrmPhysicalTablePO>()
                .eq("form_key", formKey)
                .eq("form_version", formVersion));
    }

    @Override
    public PhysicalTable selectByTableName(String tableName) {
        return mapper.selectOne(new QueryWrapper<FrmPhysicalTablePO>()
                .eq("table_name", tableName));
    }

    @Override
    public List<PhysicalTable> selectAll() {
        return cast(mapper.selectList((Wrapper<FrmPhysicalTablePO>) null));
    }

    @Override
    public List<PhysicalTable> listOrderByCreatedTimeDesc() {
        return cast(mapper.selectList(new QueryWrapper<FrmPhysicalTablePO>()
                .orderByDesc("created_time")));
    }

    @Override
    public List<PhysicalTable> listByFormKeyOrderByVersionDesc(String formKey) {
        return cast(mapper.selectList(new QueryWrapper<FrmPhysicalTablePO>()
                .eq("form_key", formKey)
                .orderByDesc("form_version")));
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

    private static List<PhysicalTable> cast(List<FrmPhysicalTablePO> rows) {
        return (List<PhysicalTable>) (List<?>) rows;
    }
}

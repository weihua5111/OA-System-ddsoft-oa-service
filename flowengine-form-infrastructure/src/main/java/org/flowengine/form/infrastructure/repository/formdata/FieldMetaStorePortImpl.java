package org.flowengine.form.infrastructure.repository.formdata;

import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import lombok.RequiredArgsConstructor;
import org.flowengine.form.domain.model.formdata.FieldMeta;
import org.flowengine.form.domain.repository.formdata.FieldMetaStorePort;
import org.flowengine.form.infrastructure.persistence.po.FrmFieldMetaPO;
import org.flowengine.form.infrastructure.mapper.FrmFieldMetaMapper;
import org.springframework.stereotype.Repository;

import java.util.List;

/**
 * FieldMeta 持久化适配器，向应用层只暴露 domain 端口。
 *
 * <p>M4 F3 批：条件序列在此逐字复刻原 application 侧 QueryWrapper
 * （eq 顺序、orderBy、inSql 片段原样保留），查询逻辑零改动。
 */
@Repository
@RequiredArgsConstructor
public class FieldMetaStorePortImpl implements FieldMetaStorePort {

    private final FrmFieldMetaMapper mapper;

    @Override
    public FieldMeta create() { return new FrmFieldMetaPO(); }

    @Override
    public List<FieldMeta> listByTableId(Long tableId) {
        return cast(mapper.selectList(new QueryWrapper<FrmFieldMetaPO>().eq("table_id", tableId)));
    }

    @Override
    public List<FieldMeta> listByTableIdOrderByOrdinal(Long tableId) {
        return cast(mapper.selectList(new QueryWrapper<FrmFieldMetaPO>()
                .eq("table_id", tableId)
                .orderByAsc("ordinal")));
    }

    @Override
    public List<FieldMeta> listByFieldNameAndTableIdInSubquery(String fieldName, String tableIdSubquery) {
        return cast(mapper.selectList(new QueryWrapper<FrmFieldMetaPO>()
                .eq("field_name", fieldName)
                .inSql("table_id", tableIdSubquery)));
    }

    @Override
    public int insert(FieldMeta entity) {
        return mapper.insert((FrmFieldMetaPO) entity);
    }

    private static List<FieldMeta> cast(List<FrmFieldMetaPO> rows) {
        return (List<FieldMeta>) (List<?>) rows;
    }
}

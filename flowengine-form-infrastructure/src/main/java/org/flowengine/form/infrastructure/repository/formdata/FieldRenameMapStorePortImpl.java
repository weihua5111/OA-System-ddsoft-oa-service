package org.flowengine.form.infrastructure.repository.formdata;

import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import lombok.RequiredArgsConstructor;
import org.flowengine.form.domain.model.formdata.FieldRenameMap;
import org.flowengine.form.domain.repository.formdata.FieldRenameMapStorePort;
import org.flowengine.form.infrastructure.persistence.po.FrmFieldRenameMapPO;
import org.flowengine.form.infrastructure.mapper.FrmFieldRenameMapMapper;
import org.springframework.stereotype.Repository;

import java.util.List;

/**
 * FieldRenameMap 持久化适配器，向应用层只暴露 domain 端口。
 *
 * <p>M4 F3 批：条件序列在此逐字复刻原 application 侧 QueryWrapper，查询逻辑零改动。
 */
@Repository
@RequiredArgsConstructor
public class FieldRenameMapStorePortImpl implements FieldRenameMapStorePort {

    private final FrmFieldRenameMapMapper mapper;

    @Override
    public FieldRenameMap create() { return new FrmFieldRenameMapPO(); }

    @Override
    public List<FieldRenameMap> listByFormKey(String formKey) {
        return cast(mapper.selectList(new QueryWrapper<FrmFieldRenameMapPO>().eq("form_key", formKey)));
    }

    @Override
    public FieldRenameMap selectByFormKeyAndNewField(String formKey, String newField) {
        return mapper.selectOne(new QueryWrapper<FrmFieldRenameMapPO>()
                .eq("form_key", formKey)
                .eq("new_field", newField));
    }

    @Override
    public int insert(FieldRenameMap entity) {
        return mapper.insert((FrmFieldRenameMapPO) entity);
    }

    @Override
    public int deleteByFormKeyAndNewField(String formKey, String newField) {
        return mapper.delete(new QueryWrapper<FrmFieldRenameMapPO>()
                .eq("form_key", formKey)
                .eq("new_field", newField));
    }

    private static List<FieldRenameMap> cast(List<FrmFieldRenameMapPO> rows) {
        return (List<FieldRenameMap>) (List<?>) rows;
    }
}

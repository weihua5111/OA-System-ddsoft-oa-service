package org.flowengine.form.domain.repository.formdata;

import com.baomidou.mybatisplus.core.conditions.Wrapper;
import org.flowengine.form.domain.model.formdata.FieldRenameMap;

import java.util.List;

/**
 * 字段关联映射仓储端口。
 */
public interface FieldRenameMapStorePort {

    FieldRenameMap create();

    List<FieldRenameMap> selectList(Wrapper<FieldRenameMap> wrapper);

    FieldRenameMap selectOne(Wrapper<FieldRenameMap> wrapper);

    int insert(FieldRenameMap entity);

    int delete(Wrapper<FieldRenameMap> wrapper);
}

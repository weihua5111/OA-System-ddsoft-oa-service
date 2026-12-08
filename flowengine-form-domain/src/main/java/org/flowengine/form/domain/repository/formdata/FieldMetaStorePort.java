package org.flowengine.form.domain.repository.formdata;

import com.baomidou.mybatisplus.core.conditions.Wrapper;
import org.flowengine.form.domain.model.formdata.FieldMeta;

import java.util.List;

/**
 * 字段元数据仓储端口。
 */
public interface FieldMetaStorePort {

    FieldMeta create();

    List<FieldMeta> selectList(Wrapper<FieldMeta> wrapper);

    int insert(FieldMeta entity);
}

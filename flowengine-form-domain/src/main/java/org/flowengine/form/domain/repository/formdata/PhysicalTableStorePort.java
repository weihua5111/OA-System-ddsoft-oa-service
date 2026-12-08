package org.flowengine.form.domain.repository.formdata;

import com.baomidou.mybatisplus.core.conditions.Wrapper;
import org.flowengine.form.domain.model.formdata.PhysicalTable;

import java.util.List;

/**
 * 物理表元数据仓储端口。
 *
 * <p>方法签名与 Mapper 等价，application 只换依赖类型不改查询逻辑。
 */
public interface PhysicalTableStorePort {

    /** 创建持久化对象实例，使 application 不必直接构造 PO。 */
    PhysicalTable create();

    PhysicalTable selectOne(Wrapper<PhysicalTable> wrapper);

    List<PhysicalTable> selectList(Wrapper<PhysicalTable> wrapper);

    PhysicalTable selectByFormKeyVersion(String formKey, Integer formVersion);

    int insertWithJsonb(PhysicalTable entity);

    int updateById(PhysicalTable entity);

    int updateByPrimaryKeyWithJsonb(PhysicalTable entity);
}

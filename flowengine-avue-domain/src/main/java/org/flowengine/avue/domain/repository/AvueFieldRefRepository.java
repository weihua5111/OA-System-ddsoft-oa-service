package org.flowengine.avue.domain.repository;

import org.flowengine.avue.domain.model.entity.AvueFieldRef;

import java.util.List;

/**
 * 20261003-chenweihua：列数据引用仓储
 */
public interface AvueFieldRefRepository {

    /**
     * 一次取某配置下的全部引用配置，避免渲染选项时逐列查库
     */
    List<AvueFieldRef> selectByConfigId(String configId);

    AvueFieldRef selectByConfigAndField(String configId, String fieldProp);

    int insert(AvueFieldRef entity);

    int updateById(AvueFieldRef entity);

    int deleteByConfigId(String configId);
}

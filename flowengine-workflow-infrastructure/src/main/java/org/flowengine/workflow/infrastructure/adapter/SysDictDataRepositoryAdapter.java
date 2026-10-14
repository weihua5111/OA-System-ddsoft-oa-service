package org.flowengine.workflow.infrastructure.adapter;

import lombok.RequiredArgsConstructor;
import org.flowengine.workflow.domain.model.form.SysDictData;
import org.flowengine.workflow.domain.repository.SysDictDataRepository;
import org.flowengine.workflow.infrastructure.workflow.mapper.SysDictDataMapper;
import org.flowengine.workflow.infrastructure.workflow.persistence.SysDictDataPO;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.stream.Collectors;

/**
 * 系统字典数据仓储适配器（DDD Infrastructure 层）
 * <p>
 * 通过 {@link SysDictDataMapper} 操作 sys_dict_data 表（只读），
 * PO 与领域模型逐字段手写互转（禁反射/BeanUtils），自定义 SQL 原样转发。
 * 本类刻意不加 {@code @Primary}：按接口类型注入即可被 Spring 唯一匹配。
 *
 * @author chenweihua
 * @since JDK 25
 */
@Component
@RequiredArgsConstructor
public class SysDictDataRepositoryAdapter implements SysDictDataRepository {

    private final SysDictDataMapper sysDictDataMapper;

    @Override
    public List<SysDictData> selectByDictType(String dictType) {
        List<SysDictDataPO> poList = sysDictDataMapper.selectByDictType(dictType);
        if (poList == null) {
            return List.of();
        }
        return poList.stream()
                .map(SysDictDataRepositoryAdapter::toDomain)
                .collect(Collectors.toList());
    }

    private static SysDictData toDomain(SysDictDataPO po) {
        if (po == null) {
            return null;
        }
        SysDictData data = new SysDictData();
        data.setDictCode(po.getDictCode());
        data.setDictType(po.getDictType());
        data.setDictLabel(po.getDictLabel());
        data.setDictValue(po.getDictValue());
        data.setDictSort(po.getDictSort());
        data.setCssClass(po.getCssClass());
        data.setListClass(po.getListClass());
        data.setIsDefault(po.getIsDefault());
        data.setStatus(po.getStatus());
        data.setCreateBy(po.getCreateBy());
        data.setCreateTime(po.getCreateTime());
        data.setUpdateBy(po.getUpdateBy());
        data.setUpdateTime(po.getUpdateTime());
        data.setRemark(po.getRemark());
        return data;
    }
}

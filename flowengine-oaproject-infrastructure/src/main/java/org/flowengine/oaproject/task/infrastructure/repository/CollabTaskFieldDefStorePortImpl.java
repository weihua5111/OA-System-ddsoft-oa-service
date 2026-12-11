package org.flowengine.oaproject.task.infrastructure.repository;

import com.baomidou.mybatisplus.core.conditions.Wrapper;
import java.io.Serializable;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.flowengine.oaproject.task.domain.model.CollabTaskFieldDef;
import org.flowengine.oaproject.task.domain.repository.CollabTaskFieldDefStorePort;
import org.flowengine.oaproject.task.infrastructure.entity.CollabTaskFieldDefPO;
import org.flowengine.oaproject.task.infrastructure.mapper.CollabTaskFieldDefMapper;
import org.springframework.stereotype.Repository;

/**
 * CollabTaskFieldDef 持久化适配器，向应用层只暴露 domain 端口。
 */
@Repository
@RequiredArgsConstructor
public class CollabTaskFieldDefStorePortImpl implements CollabTaskFieldDefStorePort {

    private final CollabTaskFieldDefMapper mapper;

    @Override
    public CollabTaskFieldDef create() {
        return new CollabTaskFieldDefPO();
    }

    @Override
    @SuppressWarnings("unchecked")
    public List<CollabTaskFieldDef> selectList(Wrapper<CollabTaskFieldDef> queryWrapper) {
        return (List<CollabTaskFieldDef>) (List<?>) mapper.selectList((Wrapper<CollabTaskFieldDefPO>) (Wrapper<?>) queryWrapper);
    }

    @Override
    public int insert(CollabTaskFieldDef entity) {
        if (entity instanceof CollabTaskFieldDefPO po) {
            return mapper.insert(po);
        }
        CollabTaskFieldDefPO po = toPo(entity);
        int rows = mapper.insert(po);
        // IdType.AUTO 自增主键由 MP 回填到落库 PO；回写调用方实例，
        // 保持 saveField 返回 getId() 的既有语义（api DTO 绑定路径）。
        entity.setId(po.getId());
        return rows;
    }

    @Override
    public int updateById(CollabTaskFieldDef entity) {
        if (entity instanceof CollabTaskFieldDefPO po) {
            return mapper.updateById(po);
        }
        return mapper.updateById(toPo(entity));
    }

    /** 非 PO 领域实例 → PO 全字段拷贝（字段集与 domain 接口一一对应，无丢字段） */
    private static CollabTaskFieldDefPO toPo(CollabTaskFieldDef e) {
        CollabTaskFieldDefPO po = new CollabTaskFieldDefPO();
        po.setId(e.getId());
        po.setProjectId(e.getProjectId());
        po.setFieldKey(e.getFieldKey());
        po.setFieldName(e.getFieldName());
        po.setFieldType(e.getFieldType());
        po.setRequired(e.getRequired());
        po.setSortOrder(e.getSortOrder());
        po.setEnabled(e.getEnabled());
        po.setOptions(e.getOptions());
        po.setCreateBy(e.getCreateBy());
        po.setCreateTime(e.getCreateTime());
        po.setUpdateBy(e.getUpdateBy());
        po.setUpdateTime(e.getUpdateTime());
        po.setDelFlag(e.getDelFlag());
        po.setTenantId(e.getTenantId());
        return po;
    }

    @Override
    public int deleteById(Serializable id) {
        return mapper.deleteById(id);
    }
}

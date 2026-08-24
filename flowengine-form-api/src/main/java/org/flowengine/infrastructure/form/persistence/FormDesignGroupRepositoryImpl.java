package org.flowengine.infrastructure.form.persistence;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.domain.model.form.aggregate.FormDesignGroup;
import org.flowengine.domain.model.form.repository.FormDesignGroupRepository;
import org.flowengine.infrastructure.form.mapper.FormDesignGroupMapper;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

/**
 * 表单设计分组仓储实现 - FormDesignGroup操作
 * 按领域对象拆分，单一职责
 *
 * @author 陈伟华 Refactor
 */
@Repository
@RequiredArgsConstructor
public class FormDesignGroupRepositoryImpl implements FormDesignGroupRepository {

    private static final org.slf4j.Logger log = org.slf4j.LoggerFactory.getLogger(FormDesignGroupRepositoryImpl.class);

    private final FormDesignGroupMapper groupMapper;

    @Override
    public Optional<FormDesignGroup> findById(String id) {
        FormDesignGroupPO po = groupMapper.selectById(id);
        return Optional.ofNullable(convertToGroup(po));
    }

    @Override
    public List<FormDesignGroup> findAll() {
        List<FormDesignGroupPO> list = groupMapper.selectList(null);
        return list.stream().map(this::convertToGroup).toList();
    }

    @Override
    public List<FormDesignGroup> findTree() {
        List<FormDesignGroupPO> list = groupMapper.selectList(null);
        return buildTree(list);
    }

    @Override
    public List<FormDesignGroup> findTreeIndex() {
        List<FormDesignGroupPO> list = groupMapper.selectAllListTo();
        return buildTree(list);
    }

    @Override
    public List<FormDesignGroup> findTreeByUserId(String userId) {
        List<FormDesignGroupPO> list = groupMapper.selectTreeDataMyInterest(userId);
        return buildTree(list);
    }

    @Override
    public List<FormDesignGroup> findAllChildrenList(String parentIds) {
        List<FormDesignGroupPO> list = groupMapper.selectAllChildrenList(parentIds);
        return list.stream().map(this::convertToGroup).toList();
    }

    @Override
    public void updateChildrenParentInfo(String id, String newParentIds, String newParentNames) {
        groupMapper.updateParentIdsInfo(id, newParentIds, newParentNames);
    }

    @Override
    public void deleteChildren(String parentIds) {
        groupMapper.deleteChildren(parentIds);
    }

    @Override
    public FormDesignGroup save(FormDesignGroup group) {
        FormDesignGroupPO po = convertToGroupPO(group);
        if (po.getId() == null || po.getId().isEmpty()) {
            po.setId(String.valueOf(System.currentTimeMillis()));
            groupMapper.insert(po);
        } else {
            groupMapper.updateById(po);
        }
        return convertToGroup(po);
    }

    @Override
    public boolean deleteByIds(String... ids) {
        for (String id : ids) {
            groupMapper.deleteById(id);
        }
        return true;
    }

    private List<FormDesignGroup> buildTree(List<FormDesignGroupPO> list) {
        return list.stream()
                .filter(po -> "0".equals(po.getParentId()) || po.getParentId() == null)
                .map(po -> buildChildren(po, list))
                .map(this::convertToGroup)
                .toList();
    }

    private FormDesignGroupPO buildChildren(FormDesignGroupPO parent, List<FormDesignGroupPO> all) {
        List<FormDesignGroupPO> children = all.stream()
                .filter(po -> parent.getId().equals(po.getParentId()))
                .map(po -> buildChildren(po, all))
                .toList();
        parent.setChildren(children);
        return parent;
    }

    private FormDesignGroup convertToGroup(FormDesignGroupPO po) {
        if (po == null) return null;
        return FormDesignGroup.builder()
                .id(po.getId())
                .name(po.getName())
                .sortNo(po.getSortNo())
                .parentId(po.getParentId())
                .parentIds(po.getParentIds())
                .parentNames(po.getParentNames())
                .createUserId(po.getCreateUserId())
                .createUserName(po.getCreateUserName())
                .createDept(po.getCreateDept())
                .createTime(po.getCreateTime())
                .updateUserId(po.getUpdateUserId())
                .updateUserName(po.getUpdateUserName())
                .updateDept(po.getUpdateDept())
                .updateTime(po.getUpdateTime())
                .delFlag(po.getDelFlag())
                .remark(po.getRemark())
                .build();
    }

    private FormDesignGroupPO convertToGroupPO(FormDesignGroup domain) {
        if (domain == null) return null;
        FormDesignGroupPO po = new FormDesignGroupPO();
        po.setId(domain.getId());
        po.setName(domain.getName());
        po.setSortNo(domain.getSortNo());
        po.setParentId(domain.getParentId());
        po.setParentIds(domain.getParentIds());
        po.setParentNames(domain.getParentNames());
        po.setCreateUserId(domain.getCreateUserId());
        po.setCreateUserName(domain.getCreateUserName());
        po.setCreateDept(domain.getCreateDept());
        po.setCreateTime(domain.getCreateTime());
        po.setUpdateUserId(domain.getUpdateUserId());
        po.setUpdateUserName(domain.getUpdateUserName());
        po.setUpdateDept(domain.getUpdateDept());
        po.setUpdateTime(domain.getUpdateTime());
        po.setDelFlag(domain.getDelFlag());
        po.setRemark(domain.getRemark());
        return po;
    }
}

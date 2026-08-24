package org.flowengine.infrastructure.im.repository;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.im.domain.model.aggregate.ImCustomList;
import org.flowengine.im.domain.model.aggregate.ImCustomListUser;
import org.flowengine.im.domain.repository.ImCustomListRepository;
import org.flowengine.im.domain.repository.ImCustomListUserRepository;
import org.flowengine.infrastructure.im.mapper.ImCustomListMapper;
import org.flowengine.infrastructure.im.mapper.ImCustomListUserMapper;
import org.flowengine.infrastructure.im.po.ImCustomListPO;
import org.flowengine.infrastructure.im.po.ImCustomListUserPO;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

/**
 * ImCustomListRepository Implementation
 *
 * @author 陈伟华
 */
@Slf4j
@Repository
@RequiredArgsConstructor
public class ImCustomListRepositoryImpl implements ImCustomListRepository {

    private final ImCustomListMapper customListMapper;
    private final ImCustomListUserMapper customListUserMapper;

    @Override
    public List<ImCustomList> findAll() {
        LambdaQueryWrapper<ImCustomListPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(ImCustomListPO::getDelFlag, "0");
        List<ImCustomListPO> pos = customListMapper.selectList(wrapper);
        return pos.stream().map(this::toDomain).toList();
    }

    @Override
    public List<ImCustomList> findByUserId(Long userId) {
        LambdaQueryWrapper<ImCustomListPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(ImCustomListPO::getUserId, userId);
        wrapper.eq(ImCustomListPO::getDelFlag, "0");
        wrapper.orderByAsc(ImCustomListPO::getListOrder);
        List<ImCustomListPO> pos = customListMapper.selectList(wrapper);
        return pos.stream().map(this::toDomain).toList();
    }

    @Override
    public Optional<ImCustomList> findById(String id) {
        ImCustomListPO po = customListMapper.selectById(id);
        return Optional.ofNullable(po).map(this::toDomain);
    }

    @Override
    public Optional<ImCustomList> findByCustomListId(String customListId) {
        LambdaQueryWrapper<ImCustomListPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(ImCustomListPO::getCustomListId, customListId);
        wrapper.eq(ImCustomListPO::getDelFlag, "0");
        ImCustomListPO po = customListMapper.selectOne(wrapper);
        return Optional.ofNullable(po).map(this::toDomain);
    }

    @Override
    public ImCustomList save(ImCustomList list) {
        ImCustomListPO po = toPO(list);
        if (list.getCustomListId() == null) {
            customListMapper.insert(po);
        } else {
            customListMapper.updateById(po);
        }
        return toDomain(po);
    }

    @Override
    public ImCustomList update(ImCustomList list) {
        ImCustomListPO po = toPO(list);
        customListMapper.updateById(po);
        return toDomain(po);
    }

    @Override
    public void deleteById(String id) {
        customListMapper.deleteById(id);
    }

    @Override
    public boolean existsByUserIdAndListName(Long userId, String listName) {
        LambdaQueryWrapper<ImCustomListPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(ImCustomListPO::getUserId, userId);
        wrapper.eq(ImCustomListPO::getListName, listName);
        wrapper.eq(ImCustomListPO::getDelFlag, "0");
        return customListMapper.exists(wrapper);
    }

    @Override
    public boolean existsByUserIdAndListNameExcludingId(Long userId, String listName, String excludeId) {
        LambdaQueryWrapper<ImCustomListPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(ImCustomListPO::getUserId, userId);
        wrapper.eq(ImCustomListPO::getListName, listName);
        wrapper.ne(ImCustomListPO::getCustomListId, excludeId);
        wrapper.eq(ImCustomListPO::getDelFlag, "0");
        return customListMapper.exists(wrapper);
    }

    private ImCustomList toDomain(ImCustomListPO po) {
        if (po == null) return null;
        ImCustomList domain = new ImCustomList();
        domain.setCustomListId(po.getCustomListId());
        domain.setUserId(po.getUserId());
        domain.setListName(po.getListName());
        domain.setListIcon(po.getListIcon());
        domain.setListColor(po.getListColor());
        domain.setListOrder(po.getListOrder());
        domain.setIsPublic(po.getIsPublic());
        domain.setAllowSearch(po.getAllowSearch());
        domain.setMaxMembers(po.getMaxMembers());
        domain.setMemberCount(po.getMemberCount());
        domain.setCreateTime(po.getCreateTime());
        domain.setUpdateTime(po.getUpdateTime());
        domain.setCreateBy(po.getCreateBy());
        domain.setUpdateBy(po.getUpdateBy());
        domain.setDelFlag(po.getDelFlag());
        domain.setRemark(po.getRemark());
        return domain;
    }

    private ImCustomListPO toPO(ImCustomList domain) {
        if (domain == null) return null;
        ImCustomListPO po = new ImCustomListPO();
        po.setCustomListId(domain.getCustomListId());
        po.setUserId(domain.getUserId());
        po.setListName(domain.getListName());
        po.setListIcon(domain.getListIcon());
        po.setListColor(domain.getListColor());
        po.setListOrder(domain.getListOrder());
        po.setIsPublic(domain.getIsPublic());
        po.setAllowSearch(domain.getAllowSearch());
        po.setMaxMembers(domain.getMaxMembers());
        po.setMemberCount(domain.getMemberCount());
        po.setCreateTime(domain.getCreateTime());
        po.setUpdateTime(domain.getUpdateTime());
        po.setCreateBy(domain.getCreateBy());
        po.setUpdateBy(domain.getUpdateBy());
        po.setDelFlag(domain.getDelFlag());
        po.setRemark(domain.getRemark());
        return po;
    }
}

package org.flowengine.infrastructure.im.repository;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.im.domain.model.aggregate.ImCustomListUser;
import org.flowengine.im.domain.repository.ImCustomListUserRepository;
import org.flowengine.infrastructure.im.mapper.ImCustomListUserMapper;
import org.flowengine.infrastructure.im.po.ImCustomListUserPO;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

/**
 * ImCustomListUserRepository Implementation
 *
 * @author 陈伟华
 */
@Slf4j
@Repository
@RequiredArgsConstructor
public class ImCustomListUserRepositoryImpl implements ImCustomListUserRepository {

    private final ImCustomListUserMapper customListUserMapper;

    @Override
    public List<ImCustomListUser> findByCustomListId(String customListId) {
        LambdaQueryWrapper<ImCustomListUserPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(ImCustomListUserPO::getCustomListId, customListId);
        wrapper.eq(ImCustomListUserPO::getDelFlag, "0");
        wrapper.orderByAsc(ImCustomListUserPO::getMemberOrder);
        wrapper.orderByDesc(ImCustomListUserPO::getAddTime);
        IPage<ImCustomListUserPO> page = customListUserMapper.selectPage(new Page<>(1, 1000), wrapper);
        return page.getRecords().stream().map(this::toDomain).toList();
    }

    @Override
    public Optional<ImCustomListUser> findById(Long id) {
        ImCustomListUserPO po = customListUserMapper.selectById(id);
        return Optional.ofNullable(po).map(this::toDomain);
    }

    @Override
    public Optional<ImCustomListUser> findByCustomListIdAndUserId(String customListId, Long userId) {
        LambdaQueryWrapper<ImCustomListUserPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(ImCustomListUserPO::getCustomListId, customListId);
        wrapper.eq(ImCustomListUserPO::getUserId, userId);
        wrapper.eq(ImCustomListUserPO::getDelFlag, "0");
        ImCustomListUserPO po = customListUserMapper.selectOne(wrapper);
        return Optional.ofNullable(po).map(this::toDomain);
    }

    @Override
    public boolean existsByCustomListIdAndUserId(String customListId, Long userId) {
        int count = customListUserMapper.countByCustomListIdAndUserId(customListId, userId);
        return count > 0;
    }

    @Override
    public ImCustomListUser save(ImCustomListUser member) {
        ImCustomListUserPO po = toPO(member);
        if (member.getId() == null) {
            customListUserMapper.insert(po);
        } else {
            customListUserMapper.updateById(po);
        }
        return toDomain(po);
    }

    @Override
    public ImCustomListUser update(ImCustomListUser member) {
        ImCustomListUserPO po = toPO(member);
        customListUserMapper.updateById(po);
        return toDomain(po);
    }

    @Override
    public void deleteById(Long id) {
        customListUserMapper.deleteById(id);
    }

    @Override
    public void deleteByCustomListIdAndUserId(String customListId, Long userId) {
        customListUserMapper.deleteByCustomListIdAndUserId(customListId, userId);
    }

    @Override
    public int countByCustomListId(String customListId) {
        return customListUserMapper.countByCustomListId(customListId);
    }

    private ImCustomListUser toDomain(ImCustomListUserPO po) {
        if (po == null) return null;
        ImCustomListUser domain = new ImCustomListUser();
        domain.setId(po.getId());
        domain.setCustomListId(po.getCustomListId());
        domain.setUserId(po.getUserId());
        domain.setUserName(po.getUserName());
        domain.setUserAvatar(po.getUserAvatar());
        domain.setNickName(po.getNickName());
        domain.setRemark(po.getRemark());
        domain.setMemberOrder(po.getMemberOrder());
        domain.setAddTime(po.getAddTime());
        domain.setCreateBy(po.getCreateBy());
        domain.setDelFlag(po.getDelFlag());
        return domain;
    }

    private ImCustomListUserPO toPO(ImCustomListUser domain) {
        if (domain == null) return null;
        ImCustomListUserPO po = new ImCustomListUserPO();
        po.setId(domain.getId());
        po.setCustomListId(domain.getCustomListId());
        po.setUserId(domain.getUserId());
        po.setUserName(domain.getUserName());
        po.setUserAvatar(domain.getUserAvatar());
        po.setNickName(domain.getNickName());
        po.setRemark(domain.getRemark());
        po.setMemberOrder(domain.getMemberOrder());
        po.setAddTime(domain.getAddTime());
        po.setCreateBy(domain.getCreateBy());
        po.setDelFlag(domain.getDelFlag());
        return po;
    }
}

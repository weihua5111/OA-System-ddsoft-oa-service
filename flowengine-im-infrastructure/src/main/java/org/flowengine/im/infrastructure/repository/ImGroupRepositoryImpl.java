package org.flowengine.im.infrastructure.repository;

import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.im.domain.model.aggregate.ImGroup;
import org.flowengine.im.domain.model.aggregate.ImGroupMember;
import org.flowengine.im.domain.repository.GroupRepository;
import org.flowengine.im.infrastructure.mapper.ImGroupMapper;
import org.flowengine.im.infrastructure.mapper.ImGroupMemberMapper;
import org.flowengine.im.infrastructure.persistence.converter.ImGroupConverter;
import org.flowengine.im.infrastructure.persistence.converter.ImGroupMemberConverter;
import org.flowengine.im.infrastructure.persistence.po.ImGroupPO;
import org.flowengine.im.infrastructure.persistence.po.ImGroupMemberPO;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

/**
 * IM群组仓储实现
 */
@Slf4j
@Repository
@RequiredArgsConstructor
public class ImGroupRepositoryImpl implements GroupRepository {

    private final ImGroupMapper groupMapper;
    private final ImGroupMemberMapper groupMemberMapper;

    @Override
    public Optional<ImGroup> findById(String groupId) {
        return Optional.ofNullable(groupMapper.selectById(groupId)).map(ImGroupConverter::toDomain);
    }

    @Override
    public List<ImGroup> findByOwnerId(Long ownerId) {
        if (ownerId == null) {
            return List.of();
        }
        QueryWrapper<ImGroupPO> wrapper = new QueryWrapper<>();
        wrapper.eq("create_user", String.valueOf(ownerId));
        wrapper.eq("del_flag", 0);
        wrapper.orderByDesc("create_time");
        return ImGroupConverter.toDomainList(groupMapper.selectList(wrapper));
    }

    @Override
    public List<ImGroup> findByIds(List<String> groupIds) {
        if (groupIds == null || groupIds.isEmpty()) {
            return List.of();
        }
        QueryWrapper<ImGroupPO> wrapper = new QueryWrapper<>();
        wrapper.in("group_id", groupIds);
        wrapper.eq("del_flag", 0);
        return ImGroupConverter.toDomainList(groupMapper.selectList(wrapper));
    }

    @Override
    public List<ImGroup> findByCreateUser(String userId) {
        Long ownerId = parseLong(userId);
        if (ownerId == null) {
            return List.of();
        }
        QueryWrapper<ImGroupPO> wrapper = new QueryWrapper<>();
        wrapper.eq("create_user", String.valueOf(ownerId));
        wrapper.eq("del_flag", 0);
        wrapper.orderByDesc("create_time");
        return ImGroupConverter.toDomainList(groupMapper.selectList(wrapper));
    }

    @Override
    public List<ImGroup> findByMember(String userId) {
        Long memberId = parseLong(userId);
        if (memberId == null) {
            return List.of();
        }
        // 使用 @Select 注解方法而非 XML（XML 可能未被正确加载）
        return groupMapper.selectGroupsByUserId(memberId);
    }

    @Override
    public ImGroup save(ImGroup group) {
        // M4 im I1：经 PO 出入并回写 MP 生成的主键（与剥离前实体直挂 Mapper 时同口径）
        ImGroupPO po = ImGroupConverter.toPO(group);
        groupMapper.insert(po);
        group.setGroupId(po.getGroupId());
        log.debug("群组已保存: groupId={}", group.getGroupId());
        return group;
    }

    @Override
    public void update(ImGroup group) {
        // 20261227-chenweihua：更新已存在群必须按主键 UPDATE；原实现复用 save() 走 insert，
        // 改群名/转让群主/全员禁言均触发 im_group_pkey 唯一约束报错。
        groupMapper.updateById(ImGroupConverter.toPO(group));
    }

    @Override
    public void deleteById(String groupId) {
        groupMapper.deleteById(groupId);
        log.debug("群组已删除: groupId={}", groupId);
    }

    @Override
    public void disband(String groupId) {
        findById(groupId).ifPresent(group -> {
            group.disband();
            groupMapper.updateById(ImGroupConverter.toPO(group));
        });
    }

    @Override
    public List<ImGroupMember> findMembers(String groupId) {
        return findMembersByGroupId(groupId);
    }

    @Override
    public List<ImGroupMember> findMembersByGroupId(String groupId) {
        QueryWrapper<ImGroupMemberPO> wrapper = new QueryWrapper<>();
        wrapper.eq("group_id", groupId);
        wrapper.eq("del_flag", "0");
        return ImGroupMemberConverter.toDomainList(groupMemberMapper.selectList(wrapper));
    }

    @Override
    public List<ImGroupMember> findMemberByUserId(String userId) {
        Long memberId = parseLong(userId);
        if (memberId == null) {
            return List.of();
        }
        QueryWrapper<ImGroupMemberPO> wrapper = new QueryWrapper<>();
        wrapper.eq("user_id", memberId);
        wrapper.eq("del_flag", "0");
        return ImGroupMemberConverter.toDomainList(groupMemberMapper.selectList(wrapper));
    }

    @Override
    public void addMember(String groupId, ImGroupMember member) {
        member.setGroupId(groupId);
        ImGroupMemberPO po = ImGroupMemberConverter.toPO(member);
        groupMemberMapper.insert(po);
        member.setId(po.getId());
    }

    @Override
    public void removeMember(String groupId, String userId) {
        Long memberId = parseLong(userId);
        if (memberId != null) {
            QueryWrapper<ImGroupMemberPO> wrapper = new QueryWrapper<>();
            wrapper.eq("group_id", groupId);
            wrapper.eq("user_id", memberId);
            wrapper.eq("del_flag", "0");
            groupMemberMapper.delete(wrapper);
        }
    }

    @Override
    public boolean isMember(String groupId, String userId) {
        if (groupId == null || groupId.isBlank() || userId == null || userId.isBlank()) {
            return false;
        }
        Long memberId = parseLong(userId);
        if (memberId == null) {
            return false;
        }
        // 当前库表无 is_in_group 列，仅用 del_flag 判断在群
        QueryWrapper<ImGroupMemberPO> wrapper = new QueryWrapper<>();
        wrapper.eq("group_id", groupId);
        wrapper.eq("user_id", memberId);
        wrapper.and(w -> w.eq("del_flag", "0").or().isNull("del_flag"));
        return groupMemberMapper.selectCount(wrapper) > 0;
    }

    private Long parseLong(String value) {
        if (value == null || value.isBlank()) {
            return null;
        }
        try {
            return Long.valueOf(value);
        } catch (NumberFormatException ignored) {
            return null;
        }
    }
}

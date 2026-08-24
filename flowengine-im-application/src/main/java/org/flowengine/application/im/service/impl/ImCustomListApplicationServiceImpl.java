package org.flowengine.application.im.service.impl;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.application.im.service.ImCustomListApplicationService;
import org.flowengine.im.domain.model.aggregate.ImCustomList;
import org.flowengine.im.domain.model.aggregate.ImCustomListUser;
import org.flowengine.im.domain.repository.ImCustomListRepository;
import org.flowengine.im.domain.repository.ImCustomListUserRepository;
import org.flowengine.im.dto.*;
import org.flowengine.infrastructure.im.mapper.ImCustomListUserMapper;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * ImCustomListApplicationService Implementation
 *
 * @author 陈伟华
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class ImCustomListApplicationServiceImpl implements ImCustomListApplicationService {

    private final ImCustomListRepository customListRepository;
    private final ImCustomListUserRepository customListUserRepository;

    @Override
    public List<CustomListDTO> getMyCustomLists(Long userId) {
        log.info("getMyCustomLists: userId={}", userId);
        List<ImCustomList> lists = customListRepository.findByUserId(userId);
        return lists.stream().map(this::toDTO).toList();
    }

    @Override
    public CustomListDTO getCustomListById(String customListId, Long userId) {
        log.info("getCustomListById: customListId={}, userId={}", customListId, userId);
        return customListRepository.findByCustomListId(customListId)
                .map(this::toDTO)
                .orElse(null);
    }

    @Override
    @Transactional
    public CustomListDTO createCustomList(Long userId, CustomListCreateDTO createDTO) {
        log.info("createCustomList: userId={}, listName={}", userId, createDTO.listName());

        if (customListRepository.existsByUserIdAndListName(userId, createDTO.listName())) {
            throw new IllegalStateException("List name already exists");
        }

        ImCustomList list = ImCustomList.create(
                userId,
                createDTO.listName(),
                createDTO.listIcon(),
                createDTO.listColor()
        );

        if (createDTO.listOrder() != null) {
            list.setListOrder(createDTO.listOrder());
        }
        if (createDTO.isPublic() != null) {
            list.setIsPublic(createDTO.isPublic());
        }
        if (createDTO.allowSearch() != null) {
            list.setAllowSearch(createDTO.allowSearch());
        }
        if (createDTO.maxMembers() != null) {
            list.setMaxMembers(createDTO.maxMembers());
        }
        if (createDTO.remark() != null) {
            list.setRemark(createDTO.remark());
        }

        ImCustomList saved = customListRepository.save(list);
        return toDTO(saved);
    }

    @Override
    @Transactional
    public CustomListDTO updateCustomList(String customListId, Long userId, CustomListUpdateDTO updateDTO) {
        log.info("updateCustomList: customListId={}, userId={}", customListId, userId);

        ImCustomList list = customListRepository.findByCustomListId(customListId)
                .orElseThrow(() -> new IllegalArgumentException("List not found"));

        if (updateDTO.listName() != null && !updateDTO.listName().equals(list.getListName())) {
            if (customListRepository.existsByUserIdAndListNameExcludingId(userId, updateDTO.listName(), customListId)) {
                throw new IllegalStateException("List name already exists");
            }
            list.updateName(updateDTO.listName());
        }
        if (updateDTO.listIcon() != null) {
            list.updateIcon(updateDTO.listIcon());
        }
        if (updateDTO.listColor() != null) {
            list.updateColor(updateDTO.listColor());
        }
        if (updateDTO.listOrder() != null) {
            list.updateOrder(updateDTO.listOrder());
        }
        if (updateDTO.isPublic() != null || updateDTO.allowSearch() != null) {
            Boolean isPublic = updateDTO.isPublic() != null ? updateDTO.isPublic() : list.getIsPublic();
            Boolean allowSearch = updateDTO.allowSearch() != null ? updateDTO.allowSearch() : list.getAllowSearch();
            list.updateVisibility(isPublic, allowSearch);
        }
        if (updateDTO.maxMembers() != null) {
            list.updateMaxMembers(updateDTO.maxMembers());
        }
        if (updateDTO.remark() != null) {
            list.setRemark(updateDTO.remark());
        }

        ImCustomList updated = customListRepository.update(list);
        return toDTO(updated);
    }

    @Override
    @Transactional
    public void deleteCustomList(String customListId, Long userId) {
        log.info("deleteCustomList: customListId={}, userId={}", customListId, userId);

        ImCustomList list = customListRepository.findByCustomListId(customListId)
                .orElseThrow(() -> new IllegalArgumentException("List not found"));

        list.markAsDeleted();
        customListRepository.update(list);
    }

    @Override
    public List<CustomListDTO.CustomListMemberDTO> getCustomListMembers(String customListId, Long userId) {
        log.info("getCustomListMembers: customListId={}, userId={}", customListId, userId);

        ImCustomList list = customListRepository.findByCustomListId(customListId)
                .orElseThrow(() -> new IllegalArgumentException("List not found"));

        List<ImCustomListUser> members = customListUserRepository.findByCustomListId(customListId);
        return members.stream().map(this::toMemberDTO).toList();
    }

    @Override
    @Transactional
    public CustomListDTO.CustomListMemberDTO addMember(String customListId, Long userId, CustomListMemberAddDTO memberDTO) {
        log.info("addMember: customListId={}, userId={}, memberUserId={}", customListId, userId, memberDTO.userId());

        ImCustomList list = customListRepository.findByCustomListId(customListId)
                .orElseThrow(() -> new IllegalArgumentException("List not found"));

        if (!list.canAddMember()) {
            throw new IllegalStateException("List has reached maximum members");
        }

        if (customListUserRepository.existsByCustomListIdAndUserId(customListId, memberDTO.userId())) {
            throw new IllegalStateException("User already in list");
        }

        ImCustomListUser member = ImCustomListUser.create(
                customListId,
                memberDTO.userId(),
                memberDTO.userName(),
                memberDTO.userAvatar()
        );

        if (memberDTO.nickName() != null) {
            member.updateNickName(memberDTO.nickName());
        }
        if (memberDTO.remark() != null) {
            member.updateRemark(memberDTO.remark());
        }
        if (memberDTO.memberOrder() != null) {
            member.updateMemberOrder(memberDTO.memberOrder());
        }

        ImCustomListUser saved = customListUserRepository.save(member);

        list.incrementMemberCount();
        customListRepository.update(list);

        return toMemberDTO(saved);
    }

    @Override
    @Transactional
    public void removeMember(String customListId, Long userId, Long memberUserId) {
        log.info("removeMember: customListId={}, userId={}, memberUserId={}", customListId, userId, memberUserId);

        ImCustomList list = customListRepository.findByCustomListId(customListId)
                .orElseThrow(() -> new IllegalArgumentException("List not found"));

        customListUserRepository.deleteByCustomListIdAndUserId(customListId, memberUserId);

        list.decrementMemberCount();
        customListRepository.update(list);
    }

    @Override
    @Transactional
    public CustomListDTO.CustomListMemberDTO updateMember(String customListId, Long memberUserId, Long userId, CustomListMemberUpdateDTO updateDTO) {
        log.info("updateMember: customListId={}, memberUserId={}, userId={}", customListId, memberUserId, userId);

        ImCustomListUser member = customListUserRepository.findByCustomListIdAndUserId(customListId, memberUserId)
                .orElseThrow(() -> new IllegalArgumentException("Member not found"));

        if (updateDTO.nickName() != null) {
            member.updateNickName(updateDTO.nickName());
        }
        if (updateDTO.remark() != null) {
            member.updateRemark(updateDTO.remark());
        }
        if (updateDTO.memberOrder() != null) {
            member.updateMemberOrder(updateDTO.memberOrder());
        }

        ImCustomListUser updated = customListUserRepository.update(member);
        return toMemberDTO(updated);
    }

    @Override
    @Transactional
    public void reorderMembers(String customListId, Long userId, List<Long> memberUserIds) {
        log.info("reorderMembers: customListId={}, userId={}, count={}", customListId, userId, memberUserIds.size());

        for (int i = 0; i < memberUserIds.size(); i++) {
            final int order = i;
            final Long memberUserId = memberUserIds.get(i);
            customListUserRepository.findByCustomListIdAndUserId(customListId, memberUserId)
                    .ifPresent(member -> {
                        member.updateMemberOrder(order);
                        customListUserRepository.update(member);
                    });
        }
    }

    private CustomListDTO toDTO(ImCustomList list) {
        List<ImCustomListUser> members = customListUserRepository.findByCustomListId(list.getCustomListId());
        List<CustomListDTO.CustomListMemberDTO> memberDTOs = members.stream().map(this::toMemberDTO).toList();

        return new CustomListDTO(
                list.getCustomListId(),
                list.getUserId(),
                list.getListName(),
                list.getListIcon(),
                list.getListColor(),
                list.getListOrder(),
                list.getIsPublic(),
                list.getAllowSearch(),
                list.getMaxMembers(),
                list.getMemberCount(),
                list.getCreateTime(),
                list.getUpdateTime(),
                list.getRemark(),
                memberDTOs
        );
    }

    private CustomListDTO.CustomListMemberDTO toMemberDTO(ImCustomListUser member) {
        return new CustomListDTO.CustomListMemberDTO(
                member.getId(),
                member.getCustomListId(),
                member.getUserId(),
                member.getUserName(),
                member.getUserAvatar(),
                member.getNickName(),
                member.getRemark(),
                member.getMemberOrder(),
                member.getAddTime()
        );
    }
}

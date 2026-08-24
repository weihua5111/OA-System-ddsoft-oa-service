package org.flowengine.application.im.service;

import org.flowengine.im.dto.*;
import org.flowengine.im.domain.model.aggregate.ImCustomList;

import java.util.List;

/**
 * Custom List Application Service Interface
 *
 * @author 陈伟华
 */
public interface ImCustomListApplicationService {

    /**
     * Get all custom lists for current user.
     */
    List<CustomListDTO> getMyCustomLists(Long userId);

    /**
     * Get custom list by ID.
     */
    CustomListDTO getCustomListById(String customListId, Long userId);

    /**
     * Create a new custom list.
     */
    CustomListDTO createCustomList(Long userId, CustomListCreateDTO createDTO);

    /**
     * Update a custom list.
     */
    CustomListDTO updateCustomList(String customListId, Long userId, CustomListUpdateDTO updateDTO);

    /**
     * Delete a custom list.
     */
    void deleteCustomList(String customListId, Long userId);

    /**
     * Get members of a custom list.
     */
    List<CustomListDTO.CustomListMemberDTO> getCustomListMembers(String customListId, Long userId);

    /**
     * Add member to a custom list.
     */
    CustomListDTO.CustomListMemberDTO addMember(String customListId, Long userId, CustomListMemberAddDTO memberDTO);

    /**
     * Remove member from a custom list.
     */
    void removeMember(String customListId, Long userId, Long memberUserId);

    /**
     * Update member in a custom list.
     */
    CustomListDTO.CustomListMemberDTO updateMember(String customListId, Long memberUserId, Long userId, CustomListMemberUpdateDTO updateDTO);

    /**
     * Reorder members in a custom list.
     */
    void reorderMembers(String customListId, Long userId, List<Long> memberUserIds);
}

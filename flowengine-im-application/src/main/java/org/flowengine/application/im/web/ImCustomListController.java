package org.flowengine.application.im.web;

import cn.dev33.satoken.annotation.SaCheckLogin;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.domain.R;
import org.flowengine.im.dto.*;
import org.flowengine.application.im.service.ImCustomListApplicationService;
import org.flowengine.infrastructure.im.config.ImSecurityUtil;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * Custom List Controller
 *
 */
@Slf4j
@Tag(name = "IM Custom List API", description = "Custom contact list management")
@Validated
@RequiredArgsConstructor
@RestController
@RequestMapping("/fe/im/custom-list")
public class ImCustomListController {

    private final ImCustomListApplicationService customListService;
    private final ImSecurityUtil securityUtil;

    /**
     * Get my custom lists
     */
    @SaCheckLogin
    @GetMapping("/list")
    @Operation(summary = "Get my custom lists", description = "Get all custom lists for current user")
    public R<List<CustomListDTO>> getMyCustomLists() {
        Long userId = securityUtil.getCurrentUserId();
        List<CustomListDTO> lists = customListService.getMyCustomLists(userId);
        return R.ok(lists);
    }

    /**
     * Get custom list by ID
     */
    @SaCheckLogin
    @GetMapping("/{customListId}")
    @Operation(summary = "Get custom list by ID", description = "Get custom list details by ID")
    public R<CustomListDTO> getCustomListById(
            @Parameter(description = "Custom List ID") @PathVariable String customListId) {
        Long userId = securityUtil.getCurrentUserId();
        CustomListDTO dto = customListService.getCustomListById(customListId, userId);
        if (dto == null) {
            return R.fail("List not found");
        }
        return R.ok(dto);
    }

    /**
     * Get members of a custom list
     */
    @SaCheckLogin
    @GetMapping("/{customListId}/members")
    @Operation(summary = "Get custom list members", description = "Get all members of a custom list")
    public R<List<CustomListDTO.CustomListMemberDTO>> getCustomListMembers(
            @Parameter(description = "Custom List ID") @PathVariable String customListId) {
        Long userId = securityUtil.getCurrentUserId();
        List<CustomListDTO.CustomListMemberDTO> members = customListService.getCustomListMembers(customListId, userId);
        return R.ok(members);
    }

    /**
     * Create a new custom list
     */
    @SaCheckLogin
    @PostMapping
    @Operation(summary = "Create custom list", description = "Create a new custom contact list")
    public R<CustomListDTO> createCustomList(@Valid @RequestBody CustomListCreateDTO createDTO) {
        Long userId = securityUtil.getCurrentUserId();
        try {
            CustomListDTO dto = customListService.createCustomList(userId, createDTO);
            return R.ok(dto);
        } catch (IllegalStateException e) {
            return R.fail(e.getMessage());
        }
    }

    /**
     * Update a custom list
     */
    @SaCheckLogin
    @PutMapping("/{customListId}")
    @Operation(summary = "Update custom list", description = "Update an existing custom contact list")
    public R<CustomListDTO> updateCustomList(
            @Parameter(description = "Custom List ID") @PathVariable String customListId,
            @Valid @RequestBody CustomListUpdateDTO updateDTO) {
        Long userId = securityUtil.getCurrentUserId();
        try {
            CustomListDTO dto = customListService.updateCustomList(customListId, userId, updateDTO);
            return R.ok(dto);
        } catch (IllegalArgumentException e) {
            return R.fail(e.getMessage());
        } catch (IllegalStateException e) {
            return R.fail(e.getMessage());
        }
    }

    /**
     * Delete a custom list
     */
    @SaCheckLogin
    @DeleteMapping("/{customListId}")
    @Operation(summary = "Delete custom list", description = "Delete a custom contact list")
    public R<Void> deleteCustomList(
            @Parameter(description = "Custom List ID") @PathVariable String customListId) {
        Long userId = securityUtil.getCurrentUserId();
        try {
            customListService.deleteCustomList(customListId, userId);
            return R.ok("success");
        } catch (IllegalArgumentException e) {
            return R.fail(e.getMessage());
        }
    }

    /**
     * Add member to a custom list
     */
    @SaCheckLogin
    @PostMapping("/{customListId}/members")
    @Operation(summary = "Add member", description = "Add a member to custom list")
    public R<CustomListDTO.CustomListMemberDTO> addMember(
            @Parameter(description = "Custom List ID") @PathVariable String customListId,
            @Valid @RequestBody CustomListMemberAddDTO memberDTO) {
        Long userId = securityUtil.getCurrentUserId();
        try {
            CustomListDTO.CustomListMemberDTO dto = customListService.addMember(customListId, userId, memberDTO);
            return R.ok(dto);
        } catch (IllegalArgumentException e) {
            return R.fail(e.getMessage());
        } catch (IllegalStateException e) {
            return R.fail(e.getMessage());
        }
    }

    /**
     * Remove member from a custom list
     */
    @SaCheckLogin
    @DeleteMapping("/{customListId}/members/{memberUserId}")
    @Operation(summary = "Remove member", description = "Remove a member from custom list")
    public R<Void> removeMember(
            @Parameter(description = "Custom List ID") @PathVariable String customListId,
            @Parameter(description = "Member User ID") @PathVariable Long memberUserId) {
        Long userId = securityUtil.getCurrentUserId();
        try {
            customListService.removeMember(customListId, userId, memberUserId);
            return R.ok("success");
        } catch (IllegalArgumentException e) {
            return R.fail(e.getMessage());
        }
    }

    /**
     * Update member in a custom list
     */
    @SaCheckLogin
    @PutMapping("/{customListId}/members/{memberUserId}")
    @Operation(summary = "Update member", description = "Update member nickname or remark")
    public R<CustomListDTO.CustomListMemberDTO> updateMember(
            @Parameter(description = "Custom List ID") @PathVariable String customListId,
            @Parameter(description = "Member User ID") @PathVariable Long memberUserId,
            @Valid @RequestBody CustomListMemberUpdateDTO updateDTO) {
        Long userId = securityUtil.getCurrentUserId();
        try {
            CustomListDTO.CustomListMemberDTO dto = customListService.updateMember(customListId, memberUserId, userId, updateDTO);
            return R.ok(dto);
        } catch (IllegalArgumentException e) {
            return R.fail(e.getMessage());
        }
    }

    /**
     * Reorder members in a custom list
     */
    @SaCheckLogin
    @PutMapping("/{customListId}/members/reorder")
    @Operation(summary = "Reorder members", description = "Reorder members in a custom list")
    public R<Void> reorderMembers(
            @Parameter(description = "Custom List ID") @PathVariable String customListId,
            @RequestBody List<Long> memberUserIds) {
        Long userId = securityUtil.getCurrentUserId();
        customListService.reorderMembers(customListId, userId, memberUserIds);
        return R.ok("success");
    }
}

package org.flowengine.admin.web.home.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.admin.application.home.dto.ContactDTO;
import org.flowengine.admin.application.home.dto.ContactSearchDTO;
import org.flowengine.admin.application.home.service.HomeDashboardAppService;
import org.flowengine.common.core.domain.R;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import cn.dev33.satoken.annotation.SaCheckLogin;

/**
 * 通讯录REST API
 *
 */
@Slf4j
@RestController
@RequiredArgsConstructor
@RequestMapping("/fe/contact")
@Tag(name = "通讯录", description = "通讯录相关接口")
@SaCheckLogin
public class ContactController {

    private final HomeDashboardAppService homeDashboardAppService;

    /**
     * 获取通讯录列表
     */
    @GetMapping("/list")
    @Operation(summary = "获取通讯录列表", description = "获取通讯录联系人列表")
    public R<List<ContactDTO>> getContactList() {
        log.info("获取通讯录列表");
        List<ContactDTO> contacts = homeDashboardAppService.getContactList();
        return R.ok(contacts);
    }

    /**
     * 搜索通讯录
     */
    @GetMapping("/search")
    @Operation(summary = "搜索通讯录", description = "根据关键字搜索通讯录")
    public R<List<ContactDTO>> searchContact(ContactSearchDTO searchDTO) {
        log.info("搜索通讯录: keyword={}", searchDTO.getKeyword());
        List<ContactDTO> contacts = homeDashboardAppService.searchContact(searchDTO);
        return R.ok(contacts);
    }
}

package org.flowengine.asset.api.controller;

import cn.dev33.satoken.annotation.SaCheckLogin;
import cn.dev33.satoken.annotation.SaCheckPermission;
import lombok.RequiredArgsConstructor;
import org.flowengine.asset.application.dto.AttachmentSaveDTO;
import org.flowengine.asset.application.service.AttachmentAppService;
import org.flowengine.asset.application.vo.AttachmentVO;
import org.flowengine.common.core.domain.R;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * 资产附件接口（3 端点）。
 */
@SaCheckLogin
@RestController("assetAttachmentController")
@RequestMapping("/asset/info/{id}/attachments")
@RequiredArgsConstructor
public class AttachmentController {

    private final AttachmentAppService attachmentAppService;

    @SaCheckPermission("asset:info:list")
    @GetMapping
    public R<List<AttachmentVO>> list(@PathVariable String id) {
        return R.ok(attachmentAppService.list(AssetContextFactory.current(), id));
    }

    @SaCheckPermission("asset:info:edit")
    @PostMapping
    public R<AttachmentVO> upload(@PathVariable String id, @RequestBody AttachmentSaveDTO dto) {
        return R.ok(attachmentAppService.upload(AssetContextFactory.current(), id, dto));
    }

    @SaCheckPermission("asset:info:edit")
    @DeleteMapping("/{fid}")
    public R<Void> remove(@PathVariable String id, @PathVariable String fid) {
        attachmentAppService.remove(AssetContextFactory.current(), id, fid);
        return R.ok();
    }
}

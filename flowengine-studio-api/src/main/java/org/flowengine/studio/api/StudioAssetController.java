package org.flowengine.studio.api;

import org.flowengine.common.core.domain.R;
import org.flowengine.studio.application.StudioAssetApplicationService;
import org.flowengine.studio.application.action.StudioWriteActionPort;
import org.flowengine.studio.domain.model.entity.StudioAsset;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.web.bind.annotation.*;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import cn.dev33.satoken.annotation.SaCheckLogin;

/**
 * Studio 素材 REST 接口
 * <p>
 * 只提供登记入口。文件本体由既有文件服务上传与托管，
 * 本接口负责在素材被拖入画布后把「文件名 / 地址 / 尺寸」这些元信息登记下来，
 * 使素材在文档被重新打开时仍能被解析出原始尺寸，而不必再请求一次图片拿尺寸。
 * <p>
 * 补列表与删除（文档 08 §7.4.1 G2 / G4）。
 *
 */
@Slf4j
@RequiredArgsConstructor
@RestController
@RequestMapping("/studio/asset")
@SaCheckLogin
public class StudioAssetController {

    private final StudioAssetApplicationService studioAssetService;
    private final StudioWriteActionPort studioWriteActionPort;

    /**
     * 某项目的素材列表。assetType 可选：image / video / font / other。
     */
    @GetMapping("/list/{projectId}")
    public R<List<StudioAsset>> list(@PathVariable String projectId,
                                     @RequestParam(required = false) String assetType) {
        Long longId = StudioIds.parse(projectId);
        if (longId == null) {
            log.warn("[StudioAsset] 无效的项目ID格式: {}", projectId);
            return R.fail("项目ID格式错误");
        }
        return R.ok(studioAssetService.selectListByProject(longId, assetType));
    }

    /** 登记素材引用（返回字符串 ID，避免前端 JSON Number 精度丢失） */
    @PostMapping
    public R<String> add(@RequestBody StudioAsset entity) {
        // 20261227-chenweihua：登记素材统一委派 Action Gateway（studio.asset.register）。
        Map<String, Object> args = new LinkedHashMap<>();
        StudioRestActionSupport.putIfNotNull(args, "projectId", StudioRestActionSupport.text(entity.getProjectId()));
        StudioRestActionSupport.putIfNotNull(args, "assetName", entity.getAssetName());
        if (entity.getAssetType() != null && !entity.getAssetType().isBlank()) {
            args.put("assetType", entity.getAssetType().trim());
        }
        StudioRestActionSupport.putIfNotNull(args, "mimeType", entity.getMimeType());
        StudioRestActionSupport.putIfNotNull(args, "fileUrl", entity.getFileUrl());
        StudioRestActionSupport.putIfNotNull(args, "fileSize", entity.getFileSize());
        StudioRestActionSupport.putIfNotNull(args, "width", entity.getWidth());
        StudioRestActionSupport.putIfNotNull(args, "height", entity.getHeight());
        Map<String, Object> outcome = studioWriteActionPort.invoke("studio.asset.register", args,
                StudioRestActionSupport.requestKey(), StudioRestActionSupport.confirmCode());
        if (!StudioRestActionSupport.isSuccess(outcome)) {
            return StudioRestActionSupport.fail(outcome);
        }
        String assetId = StudioRestActionSupport.text(StudioRestActionSupport.result(outcome), "assetId");
        return R.ok("操作成功", assetId);
    }

    /** 批量删除素材登记（逗号分隔 ID）。不删文件服务上的本体。 */
    @DeleteMapping("/{ids}")
    public R<Void> remove(@PathVariable String ids) {
        List<Long> idList = StudioIds.parseList(ids);
        if (idList.isEmpty()) {
            log.warn("[StudioAsset] 批量删除时ID列表为空: {}", ids);
            return R.fail("请选择要删除的素材");
        }
        // 20261227-chenweihua：删除素材统一委派 Action Gateway（studio.asset.delete）。
        Map<String, Object> outcome = studioWriteActionPort.invoke("studio.asset.delete",
                Map.of("ids", StudioRestActionSupport.stringList(idList)),
                StudioRestActionSupport.requestKey(), StudioRestActionSupport.confirmCode());
        if (!StudioRestActionSupport.isSuccess(outcome)) {
            return StudioRestActionSupport.fail(outcome);
        }
        return R.ok();
    }
}

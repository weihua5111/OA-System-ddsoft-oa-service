package org.flowengine.studio.api;

import org.flowengine.common.core.domain.R;
import org.flowengine.studio.application.StudioAssetApplicationService;
import org.flowengine.studio.domain.model.entity.StudioAsset;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.web.bind.annotation.*;

/**
 * Studio 素材 REST 接口
 * <p>
 * 20260916-chenweihua: 只提供登记入口。文件本体由既有文件服务上传与托管，
 * 本接口负责在素材被拖入画布后把「文件名 / 地址 / 尺寸」这些元信息登记下来，
 * 使素材在文档被重新打开时仍能被解析出原始尺寸，而不必再请求一次图片拿尺寸。
 *
 * @author chenweihua
 */
@Slf4j
@RequiredArgsConstructor
@RestController
@RequestMapping("/studio/asset")
public class StudioAssetController {

    private final StudioAssetApplicationService studioAssetService;

    /** 登记素材引用（返回字符串 ID，避免前端 JSON Number 精度丢失） */
    @PostMapping
    public R<String> add(@RequestBody StudioAsset entity) {
        Long id = studioAssetService.insert(entity);
        return R.ok(String.valueOf(id));
    }
}

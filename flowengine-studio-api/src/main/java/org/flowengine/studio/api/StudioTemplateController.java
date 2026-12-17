package org.flowengine.studio.api;

import cn.dev33.satoken.annotation.SaCheckLogin;
import cn.dev33.satoken.annotation.SaCheckPermission;
import org.flowengine.common.core.domain.R;
import org.flowengine.studio.application.StudioTemplateApplicationService;
import org.flowengine.studio.domain.model.entity.StudioTemplate;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * 20261216-chenweihua-Studio 本地模板 REST 接口。
 *
 * <p>权限点 studio:template:list / save / delete 与迁移 V20261216_03 登记的权限串逐字一致；
 * studio 其余接口只有登录态校验，模板可被任意登录用户另存与删除，因此单独挂权限点。</p>
 */
@Slf4j
@RequiredArgsConstructor
@RestController
@RequestMapping("/studio/template")
@SaCheckLogin
public class StudioTemplateController {

    private final StudioTemplateApplicationService studioTemplateService;

    /** 本地模板列表（本实例另存 + 市场安装） */
    @SaCheckPermission("studio:template:list")
    @GetMapping("/list")
    public R<List<StudioTemplate>> list(@RequestParam(required = false) String scope,
                                        @RequestParam(required = false) String keyword) {
        return R.ok(studioTemplateService.selectList(scope, keyword));
    }

    /** 另存为模板（返回落库后的完整模板） */
    @SaCheckPermission("studio:template:save")
    @PostMapping
    public R<StudioTemplate> add(@RequestBody StudioTemplate entity) {
        return R.ok(studioTemplateService.insert(entity));
    }

    /** 批量删除模板（逗号分隔的 ID 字符串） */
    @SaCheckPermission("studio:template:delete")
    @DeleteMapping("/{ids}")
    public R<Void> remove(@PathVariable String ids) {
        List<Long> idList = StudioIds.parseList(ids);
        if (idList.isEmpty()) {
            log.warn("[StudioTemplate] 批量删除时ID列表为空: {}", ids);
            return R.fail("请选择要删除的模板");
        }
        studioTemplateService.deleteByIds(idList);
        return R.ok();
    }
}

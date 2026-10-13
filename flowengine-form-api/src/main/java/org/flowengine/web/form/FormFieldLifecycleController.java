package org.flowengine.web.form;

import cn.dev33.satoken.annotation.SaCheckPermission;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.domain.R;
import org.flowengine.form.application.formdata.FieldLifecycleQueryService;
import org.flowengine.form.application.formdata.dto.RetiredFieldVO;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * 20261013-chenweihua: 字段生命周期查询 Controller（清单 B1 / F1.5）
 *
 * <p><b>⚠️ 落位说明（与清单任务卡写的路径不同，以实际包结构为准）</b>：
 * 清单写的是 {@code flowengine-form-application/.../org/flowengine/web/formdata/}，
 * 但实测本项目 form 模块的 Controller 一律在 {@code flowengine-form-api} 模块的
 * {@code org.flowengine.web.form} 包下（见 FormDesignController / FormTableStatusController），
 * 且 flowengine-form-application 里<b>根本不存在</b> {@code org.flowengine.web} 包。
 * 按 DromaraApplication 的 {@code scanBasePackages = {"org.flowengine"}}，
 * 放在 flow-engine-api 的 org.flowengine.web.form 下能被扫到；
 * 放进 flowengine-form-application 的 org.flowengine.web.formdata 则是新建一个
 * 与现有约定不一致的包。故跟随现有结构。</p>
 *
 * @author chenweihua
 */
@Slf4j
@RestController
@RequiredArgsConstructor
@RequestMapping("/formdata/fields")
public class FormFieldLifecycleController {

    private final FieldLifecycleQueryService lifecycleQueryService;

    /**
     * 20261013-chenweihua: 查该版本全部字段元数据（含 lifecycle）
     *
     * @param formKey     表单 key，如 fd_6
     * @param formVersion 版本号
     */
    @SaCheckPermission("formdata:field:list")
    @GetMapping("/{formKey}/{formVersion}")
    public R<List<RetiredFieldVO>> listFields(@PathVariable String formKey,
                                             @PathVariable Integer formVersion) {
        try {
            return R.ok(lifecycleQueryService.listFields(formKey, formVersion));
        } catch (Exception e) {
            log.error("查询字段元数据失败 formKey={}, version={}", formKey, formVersion, e);
            return R.fail("查询失败：" + e.getMessage());
        }
    }

    /**
     * 20261013-chenweihua: 跨版本查全部退役字段（供「同名字段关联」对话框用）
     *
     * <p>路由顺序说明：{@code /retired/{formKey}} 与 {@code /{formKey}/{formVersion}}
     * 不冲突 —— 前者第二段是字面量 {@code retired}，后者第一段是 formKey，
     * Spring 的路径匹配优先级保证字面量段先命中。</p>
     */
    @SaCheckPermission("formdata:field:list")
    @GetMapping("/retired/{formKey}")
    public R<List<RetiredFieldVO>> listRetiredFields(@PathVariable String formKey) {
        try {
            return R.ok(lifecycleQueryService.listRetiredFields(formKey));
        } catch (Exception e) {
            log.error("查询退役字段失败 formKey={}", formKey, e);
            return R.fail("查询失败：" + e.getMessage());
        }
    }
}

package org.flowengine.admin.web.business;

import cn.dev33.satoken.annotation.SaCheckPermission;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.domain.R;
import org.flowengine.admin.application.business.service.DemoConfigService;
import org.flowengine.admin.domain.model.business.entity.DemoConfig;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * 演示模式配置控制器
 * 参照oa-jees…演示模式设置功能
 */
@Slf4j
@Validated
@RestController("feDemoConfigController")
@RequestMapping("/fe/business/demo")
@RequiredArgsConstructor
public class DemoConfigController {

    private final DemoConfigService demoConfigService;

    /**
     * 获取演示模式配置
     *
     * <p>20261019-安全审计整改项#36：三个读接口都直接返回 {@link DemoConfig} 实体，
     * 而 {@code demoPassword} 既无 {@code @JsonIgnore}、也无 {@code @TableField} 写入策略，
     * 且该字段在库里是**明文**（对比 {@code DatabaseConnection} 至少还有 passwordEncryptor 加密）。
     * 凡是持有 {@code system:demo:list} / {@code system:demo:query} 的账号都能直接读到演示账号口令。</p>
     *
     * <p>为什么可以安全置空（逐条核过）：
     * <ol>
     *   <li>全仓 grep {@code getDemoPassword} / {@code setDemoPassword} **零命中** ——
     *       该字段没有任何业务读取方，纯写入的死数据，置空不影响任何逻辑；</li>
     *   <li>oa-web 里 {@code business/demo} 零匹配，没有对应页面，不存在前端回传链路；</li>
     *   <li>更新走 {@code DemoConfigServiceImpl#save → demoConfigMapper.updateById}，
     *       MyBatis-Plus 默认 {@code updateStrategy = NOT_NULL}
     *       （mybatis-plus-core 3.5.17 字节码实测，全仓无覆盖配置），
     *       回传空密码时该列被跳过，不会把库中值抹掉。</li>
     * </ol></p>
     */
    @SaCheckPermission("system:demo:list")
    @GetMapping("/config")
    public R<DemoConfig> getConfig() {
        return R.ok(mask(demoConfigService.getConfig()));
    }

    /**
     * 获取演示模式配置列表
     */
    @SaCheckPermission("system:demo:list")
    @GetMapping("/list")
    public R<List<DemoConfig>> list() {
        List<DemoConfig> list = demoConfigService.list();
        if (list != null) {
            list.forEach(this::mask);
        }
        return R.ok(list);
    }

    /**
     * 获取演示模式配置详情
     */
    @SaCheckPermission("system:demo:query")
    @GetMapping("/{id}")
    public R<DemoConfig> getById(@PathVariable Long id) {
        return R.ok(mask(demoConfigService.getById(id)));
    }

    /**
     * 置空演示账号口令（只清口令，其余字段原样返回）。
     */
    private DemoConfig mask(DemoConfig config) {
        if (config != null) {
            config.setDemoPassword(null);
        }
        return config;
    }

    /**
     * 保存演示模式配置
     */
    @SaCheckPermission("system:demo:add")
    @PostMapping
    public R<Void> save(@Validated @RequestBody DemoConfig entity) {
        return toAjax(demoConfigService.save(entity));
    }

    /**
     * 更新演示模式配置
     */
    @SaCheckPermission("system:demo:edit")
    @PutMapping
    public R<Void> update(@Validated @RequestBody DemoConfig entity) {
        return toAjax(demoConfigService.save(entity));
    }

    /**
     * 删除演示模式配置
     */
    @SaCheckPermission("system:demo:remove")
    @DeleteMapping("/{id}")
    public R<Void> delete(@PathVariable Long id) {
        return toAjax(demoConfigService.deleteById(id));
    }

    /**
     * 启用演示模式
     */
    @SaCheckPermission("system:demo:edit")
    @PutMapping("/enable/{id}")
    public R<Void> enable(@PathVariable Long id) {
        return toAjax(demoConfigService.enable(id));
    }

    /**
     * 禁用演示模式
     */
    @SaCheckPermission("system:demo:edit")
    @PutMapping("/disable/{id}")
    public R<Void> disable(@PathVariable Long id) {
        return toAjax(demoConfigService.disable(id));
    }

    /**
     * 检查是否启用演示模式
     */
    @GetMapping("/isEnabled")
    public R<Boolean> isEnabled() {
        return R.ok(demoConfigService.isEnabled());
    }

    /**
     * 统一响应转换
     */
    private R<Void> toAjax(boolean result) {
        return result ? R.ok() : R.fail();
    }
}

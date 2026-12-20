package org.flowengine.superform.api;

import com.baomidou.mybatisplus.core.metadata.IPage;
import org.flowengine.common.core.domain.R;
import org.flowengine.common.mybatis.core.page.TableDataInfo;
import org.flowengine.superform.application.SuperFormConfigApplicationService;
import org.flowengine.superform.domain.model.entity.SuperFormConfig;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.web.bind.annotation.*;

import java.util.Arrays;
import java.util.List;
import cn.dev33.satoken.annotation.SaCheckLogin;

/**
 * 超级表单配置 REST 接口
 * <p>
 * 提供配置的增删改查 API，前端通过此接口管理「主表表单 + 选择表格」组合的超级表单实例。
 * <p>
 * ID 安全：路径参数统一使用 String 接收，内部转为 Long；主表表单 ID（formDesign 的
 * formId）为 Integer，随请求体传入。雪花 ID 在 JSON 反序列化 / URL 参数传递时若用 Number
 * 必然丢失精度，故主键与 tableId 以 String 进出，由 Jackson ToStringSerializer 保证精度。
 *
 * 新增超级表单配置模块接口。
 * 权限：暂未挂 @SaCheckPermission——权限点需由 sys_menu 种子数据登记后方可拦截，
 * 先行放开以保证接口可联调；生产环境应补充 superform:config:* 权限码并分配角色。
 */
@Slf4j
@RequiredArgsConstructor
@RestController
@RequestMapping("/superform/config")
@SaCheckLogin
public class SuperFormConfigController {

    private final SuperFormConfigApplicationService superFormConfigService;

    /**
     * 分页查询配置列表
     */
    @GetMapping("/list")
    public R<TableDataInfo<SuperFormConfig>> list(
            @RequestParam(defaultValue = "1") Integer pageNum,
            @RequestParam(defaultValue = "10") Integer pageSize,
            @RequestParam(required = false) String configName,
            @RequestParam(required = false) String status) {
        IPage<SuperFormConfig> page = superFormConfigService.selectPage(pageNum, pageSize, configName, status);
        return R.ok(TableDataInfo.build(page));
    }

    /**
     * 根据ID查询配置详情
     */
    @GetMapping("/{id}")
    public R<SuperFormConfig> getInfo(@PathVariable String id) {
        Long longId = parseIdSafely(id);
        if (longId == null) {
            log.warn("[SuperFormConfig] 无效的配置ID格式: {}", id);
            return R.fail("配置ID格式错误");
        }
        return R.ok(superFormConfigService.selectById(longId));
    }

    /**
     * 新增配置（返回 String 类型 ID，避免前端 JSON Number 精度丢失）
     */
    @PostMapping
    public R<String> add(@RequestBody SuperFormConfig entity) {
        Long id = superFormConfigService.insert(entity);
        // 必须走双参重载。R 有 ok(String msg) 这个「只设 msg、data 留 null」
        // 的重载，直接 R.ok(String.valueOf(id)) 会命中它 —— ID 被塞进 msg，前端从 data 取不到新配置 ID。
        return R.ok("创建成功", String.valueOf(id));
    }

    /**
     * 修改配置
     */
    @PutMapping
    public R<Void> edit(@RequestBody SuperFormConfig entity) {
        superFormConfigService.update(entity);
        return R.ok();
    }

    /**
     * 批量删除配置（逗号分隔的 ID 字符串）
     */
    @DeleteMapping("/{ids}")
    public R<Void> remove(@PathVariable String ids) {
        List<Long> idList = parseIdListSafely(ids);
        if (idList.isEmpty()) {
            log.warn("[SuperFormConfig] 批量删除时ID列表为空: {}", ids);
            return R.fail("请选择要删除的配置");
        }
        superFormConfigService.deleteByIds(idList);
        return R.ok();
    }

    // ===================== 私有工具方法 =====================

    /** 安全解析单个 String ID 为 Long */
    private Long parseIdSafely(String id) {
        if (id == null || id.isBlank()) {
            return null;
        }
        try {
            return Long.valueOf(id.trim());
        } catch (NumberFormatException e) {
            return null;
        }
    }

    /** 安全解析逗号分隔的 String ID 列表为 List&lt;Long&gt; */
    private List<Long> parseIdListSafely(String ids) {
        if (ids == null || ids.isBlank()) {
            return List.of();
        }
        return Arrays.stream(ids.split(","))
                .map(String::trim)
                .filter(s -> !s.isEmpty())
                .map(s -> {
                    try {
                        return Long.valueOf(s);
                    } catch (NumberFormatException e) {
                        log.warn("[SuperFormConfig] 跳过无效ID: {}", s);
                        return null;
                    }
                })
                .filter(java.util.Objects::nonNull)
                .toList();
    }
}

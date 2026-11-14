package org.flowengine.avue.api;

import cn.dev33.satoken.annotation.SaCheckPermission;
import com.baomidou.mybatisplus.core.metadata.IPage;
import org.flowengine.avue.application.AvueConfigApplicationService;
import org.flowengine.avue.domain.model.entity.AvueConfig;
import org.flowengine.common.core.domain.R;
import org.flowengine.common.mybatis.core.page.TableDataInfo;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.web.bind.annotation.*;

import java.util.Arrays;
import java.util.List;

/**
 * Avue CRUD 配置管理 REST 接口
 * <p>
 * 提供配置的增删改查 API，前端通过此接口管理 Avue 表格配置实例。
 * <p>
 * ID 安全：所有路径参数统一使用 String 接收，内部转为 Long。
 * 原因：JavaScript 的 Number 类型最大安全整数是 2^53-1（约 16 位），
 * 而本项目使用 19 位雪花 ID，在 JSON 反序列化 / URL 参数传递时必然丢失精度。
 * 后端用 String 接收后再用 Long.valueOf() 精确转换，彻底规避此问题。
 *
 * @author FlowEngine Team
 */
@Slf4j
@RequiredArgsConstructor
@RestController
@RequestMapping("/avue/config")
public class AvueConfigController {

    private final AvueConfigApplicationService avueConfigService;

    /**
     * 分页查询配置列表
     *
     * @param pageNum    当前页码（默认1）
     * @param pageSize   每页条数（默认10）
     * @param configName 配置名称（模糊查询）
     * @param status     状态
     */
    // 20261003-chenweihua：配置接口此前无任何鉴权，补权限码（权限点已在 20261003_chenweihua_avue_permissions.sql 登记）
    @SaCheckPermission("avue:config:query")
    @GetMapping("/list")
    public R<TableDataInfo<AvueConfig>> list(
            @RequestParam(defaultValue = "1") Integer pageNum,
            @RequestParam(defaultValue = "10") Integer pageSize,
            @RequestParam(required = false) String configName,
            @RequestParam(required = false) String status) {
        IPage<AvueConfig> page = avueConfigService.selectPage(pageNum, pageSize, configName, status);
        return R.ok(TableDataInfo.build(page));
    }

    /**
     * 根据ID查询配置详情
     * <p>
     * 使用 String 接收路径参数，避免前端传递 19 位雪花 ID 时精度丢失。
     * 内部用 Long.valueOf() 安全转换，格式异常时返回友好提示而非 400。
     */
    @SaCheckPermission("avue:config:query")
    @GetMapping("/{id}")
    public R<AvueConfig> getInfo(@PathVariable String id) {
        Long longId = parseIdSafely(id);
        if (longId == null) {
            log.warn("[AvueConfig] 无效的配置ID格式: {}", id);
            return R.fail("配置ID格式错误");
        }
        return R.ok(avueConfigService.selectById(longId));
    }

    /**
     * 新增配置（返回 String 类型 ID，避免前端 JSON Number 精度丢失）
     */
    @SaCheckPermission("avue:config:add")
    @PostMapping
    public R<String> add(@RequestBody AvueConfig entity) {
        Long id = avueConfigService.insert(entity);
        return R.ok(String.valueOf(id));
    }

    /**
     * 修改配置
     * <p>
     * 20261114-chenweihua：入参可带 version（读取详情时拿到的值），服务端据此做乐观锁校验；
     * 命中冲突返回 code=409，前端提示重新加载，避免后写者静默覆盖前者。
     * 返回更新后的版本号，前端存下来供下次保存使用，省掉一次详情回查。
     */
    @SaCheckPermission("avue:config:edit")
    @PutMapping
    public R<Integer> edit(@RequestBody AvueConfig entity) {
        return R.ok(avueConfigService.update(entity));
    }

    /**
     * 批量删除配置（逗号分隔的 ID 字符串）
     * <p>
     * 使用 String 接收，逐个解析为 Long，避免前端批量传 ID 时精度丢失。
     * 单个或多个 ID 均通过逗号分隔传入，如 "/avue-config/123,456"。
     */
    @SaCheckPermission("avue:config:remove")
    @DeleteMapping("/{ids}")
    public R<Void> remove(@PathVariable String ids) {
        List<Long> idList = parseIdListSafely(ids);
        if (idList.isEmpty()) {
            log.warn("[AvueConfig] 批量删除时ID列表为空: {}", ids);
            return R.fail("请选择要删除的配置");
        }
        avueConfigService.deleteByIds(idList);
        return R.ok();
    }

    // ===================== 私有工具方法 =====================

    /**
     * 安全解析单个 String ID 为 Long
     *
     * @param id 字符串形式的 ID（来自 URL 路径参数）
     * @return 解析成功的 Long；格式异常返回 null（调用方需判空）
     */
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

    /**
     * 安全解析逗号分隔的 String ID 列表为 List&lt;Long&gt;
     * <p>
     * 跳过空项和格式错误的 ID，保证列表中每个元素都是有效的 Long。
     *
     * @param ids 逗号分隔的 ID 字符串，如 "123,456,789"
     * @return 有效 ID 列表（可能为空列表但不会为 null）
     */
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
                        log.warn("[AvueConfig] 跳过无效ID: {}", s);
                        return null;
                    }
                })
                .filter(java.util.Objects::nonNull)
                .toList();
    }
}

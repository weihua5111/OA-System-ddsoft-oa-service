package org.flowengine.avue.api;

import com.baomidou.mybatisplus.core.metadata.IPage;
import lombok.RequiredArgsConstructor;
import org.flowengine.avue.application.AvueConfigApplicationService;
import org.flowengine.avue.domain.model.entity.AvueConfig;
import org.flowengine.common.core.domain.R;
import org.flowengine.common.mybatis.core.page.TableDataInfo;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * Avue CRUD 配置管理 REST 接口
 * <p>
 * 提供配置的增删改查 API，前端通过此接口管理 Avue 表格配置实例。
 *
 * @author FlowEngine Team
 */
@RestController
@RequestMapping("/avue/config")
@RequiredArgsConstructor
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
     */
    @GetMapping("/{id}")
    public R<AvueConfig> getInfo(@PathVariable Long id) {
        return R.ok(avueConfigService.selectById(id));
    }

    /**
     * 新增配置（返回 String 类型 ID，避免前端 JSON Number 精度丢失）
     */
    @PostMapping
    public R<String> add(@RequestBody AvueConfig entity) {
        Long id = avueConfigService.insert(entity);
        return R.ok(String.valueOf(id));
    }

    /**
     * 修改配置
     */
    @PutMapping
    public R<Void> edit(@RequestBody AvueConfig entity) {
        avueConfigService.update(entity);
        return R.ok();
    }

    /**
     * 批量删除配置
     */
    @DeleteMapping("/{ids}")
    public R<Void> remove(@PathVariable Long[] ids) {
        avueConfigService.deleteByIds(List.of(ids));
        return R.ok();
    }
}

package org.flowengine.admin.web.business;

import cn.dev33.satoken.annotation.SaCheckLogin;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.admin.domain.model.business.entity.ColumnEntity;
import org.flowengine.admin.infrastructure.business.mapper.ColumnMapper;
import org.flowengine.common.core.domain.R;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * 服务栏目管理控制器
 * <p>
 * 路径：/system/column/*
 * <p>
 * 2026-08-08 新增：原 /system/column/list 接口无对应 Controller，Spring 静态资源兜底抛
 * NoResourceFoundException 报 500。本控制器提供 list / tree 接口，
 * 供前端 add-business-setting.vue、basics-setting.vue 等栏目下拉选择场景使用。
 *
 * @author 陈伟华
 */
@Slf4j
@RestController("feColumnAdminController")
@RequiredArgsConstructor
@Tag(name = "个人设置-服务栏目管理", description = "服务栏目管理相关接口")
@RequestMapping("/system/column")
public class ColumnAdminController {

    private final ColumnMapper columnMapper;

    /**
     * 获取栏目列表（扁平结构）
     * <p>前端 add-business-setting.vue：loadColumnList → 直接遍历 [{id, name}]</p>
     */
    @SaCheckLogin
    @GetMapping("/list")
    @Operation(summary = "获取栏目列表")
    public R<List<ColumnEntity>> list() {
        log.info("获取服务栏目列表");
        // 过滤已删除 + 按 sort 升序
        LambdaQueryWrapper<ColumnEntity> wrapper = new LambdaQueryWrapper<>();
        wrapper.orderByAsc(ColumnEntity::getSort);
        return R.ok(columnMapper.selectList(wrapper));
    }

    /**
     * 获取栏目树（按 moduleId 分组）
     * <p>前端 basics-setting.vue：fetchGetColumnTree → transformTreeData 期望 children 字段</p>
     */
    @SaCheckLogin
    @GetMapping("/tree")
    @Operation(summary = "获取栏目树")
    public R<List<Map<String, Object>>> tree() {
        log.info("获取服务栏目树");
        // 全量加载（数据量小），按 moduleId 分组构建树根
        List<ColumnEntity> all = columnMapper.selectList(
            new LambdaQueryWrapper<ColumnEntity>().orderByAsc(ColumnEntity::getSort)
        );

        // 根节点：按 moduleId 聚合
        Map<Long, List<Map<String, Object>>> grouped = new HashMap<>();
        for (ColumnEntity c : all) {
            Long mid = c.getModuleId();
            if (mid == null) continue;
            grouped.computeIfAbsent(mid, k -> new ArrayList<>()).add(toNode(c));
        }

        List<Map<String, Object>> roots = new ArrayList<>();
        grouped.forEach((mid, children) -> {
            Map<String, Object> root = new HashMap<>();
            root.put("id", mid);
            root.put("name", "模块" + mid);
            root.put("title", "模块" + mid);
            root.put("children", children);
            roots.add(root);
        });
        return R.ok(roots);
    }

    /** 实体 → 树节点。暴露 id/name/title 兼容前端的 label/key 取值。 */
    private Map<String, Object> toNode(ColumnEntity c) {
        Map<String, Object> node = new HashMap<>();
        node.put("id", c.getId());
        node.put("name", c.getName());
        node.put("title", c.getName());
        node.put("sort", c.getSort());
        node.put("moduleId", c.getModuleId());
        return node;
    }
}
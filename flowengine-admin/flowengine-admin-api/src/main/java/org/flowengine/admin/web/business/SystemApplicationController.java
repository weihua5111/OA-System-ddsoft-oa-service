package org.flowengine.admin.web.business;

import cn.dev33.satoken.annotation.SaCheckLogin;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.admin.application.business.service.AppClassifyService;
import org.flowengine.admin.application.vo.AppClassifyTreeVO;
import org.flowengine.admin.domain.model.business.entity.AppEntity;
import org.flowengine.admin.infrastructure.business.mapper.AppMapper;
import org.flowengine.common.core.domain.R;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * 应用列表控制器（personal-setting basics.vue / service-config-setting.vue / add-business-setting.vue 消费）
 * 路径：/system/application/list、/system/application/groupTree
 * 20261002-补齐：原 404 接口，返回 fe_app 表数组（前端 fetchGetApplicationList 期望 res.data 为数组）
 *
 * @author ChenWeihua
 */
@Slf4j
@RestController("feSystemApplicationController")
@RequiredArgsConstructor
@Tag(name = "个人设置-应用列表", description = "applicationsetting 应用列表")
@RequestMapping("/system/application")
public class SystemApplicationController {

    private final AppMapper appMapper;
    private final AppClassifyService appClassifyService;

    /**
     * 获取应用列表（数组结构）
     * GET /system/application/list
     */
    @SaCheckLogin
    @GetMapping("/list")
    @Operation(summary = "获取应用列表")
    public R<List<AppEntity>> list(
            @RequestParam(required = false) Integer pageNum,
            @RequestParam(required = false) Integer pageSize,
            @RequestParam(required = false) String appName) {
        try {
            LambdaQueryWrapper<AppEntity> wrapper = new LambdaQueryWrapper<>();
            if (appName != null && !appName.isBlank()) {
                wrapper.like(AppEntity::getAppName, appName);
            }
            wrapper.orderByAsc(AppEntity::getSort).orderByAsc(AppEntity::getId);
            List<AppEntity> list = appMapper.selectList(wrapper);
            return R.ok(list);
        } catch (Exception e) {
            log.error("查询应用列表失败", e);
            return R.fail("查询失败: " + e.getMessage());
        }
    }

    /**
     * 获取应用分类树（add-business-setting.vue 的 loadGroupSelect 消费）
     * GET /system/application/groupTree?typeStatus=1
     * 返回树形数组 {id, name, parentId, children}（前端 transformTreeData 期望 name/id/children）
     */
    @SaCheckLogin
    @GetMapping("/groupTree")
    @Operation(summary = "获取应用分类树")
    public R<List<Map<String, Object>>> groupTree(
            @RequestParam(required = false) Integer typeStatus) {
        try {
            List<AppClassifyTreeVO> tree = appClassifyService.getTree();
            return R.ok(convertClassifyTree(tree));
        } catch (Exception e) {
            log.error("获取应用分类树失败", e);
            return R.fail("查询失败: " + e.getMessage());
        }
    }

    /** AppClassifyTreeVO → {id, name, parentId, children} */
    private List<Map<String, Object>> convertClassifyTree(List<AppClassifyTreeVO> tree) {
        List<Map<String, Object>> result = new ArrayList<>();
        if (tree == null) {
            return result;
        }
        for (AppClassifyTreeVO vo : tree) {
            Map<String, Object> item = new HashMap<>();
            item.put("id", vo.getId());
            item.put("name", vo.getClassifyName());
            item.put("parentId", vo.getParentId());
            item.put("children", convertClassifyTree(vo.getChildren()));
            result.add(item);
        }
        return result;
    }
}
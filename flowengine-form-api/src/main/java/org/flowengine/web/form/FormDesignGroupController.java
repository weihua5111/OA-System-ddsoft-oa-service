package org.flowengine.web.form;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.domain.R;
import org.flowengine.common.satoken.utils.LoginHelper;
import org.flowengine.application.form.dto.FormDesignGroupSaveDTO;
import org.flowengine.application.form.service.FormDesignApplicationService;
import org.flowengine.domain.model.form.aggregate.FormDesignGroup;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

/**
 * 20260328-陈伟华-表单设计分类 Controller（兼容旧版 API）
 * 迁移自 jeespring-formdesign/FormDesignGroupController.java
 */
@RestController
@RequiredArgsConstructor
@RequestMapping("/admin/formDesign/group")
public class FormDesignGroupController {

    private static final org.slf4j.Logger log = org.slf4j.LoggerFactory.getLogger(FormDesignGroupController.class);

    private final FormDesignApplicationService formDesignService;

    /**
     * 20260328-陈伟华-保存分类
     */
    // R2-F-07：管理端全局表单分类写操作无已注册权限点，按规范用管理员内联守卫
    @PostMapping("/save")
    public R<Void> save(@RequestBody FormDesignGroupSaveDTO dto) {
        try {
            if (!LoginHelper.isAdmin()) {
                return R.fail("无权维护表单分类");
            }
            String userId = LoginHelper.getUserIdStr();
            String userName = LoginHelper.getUsername();
            boolean result = formDesignService.saveGroup(dto, userId, userName);
            if (result) {
                return R.ok();
            } else {
                return R.fail("保存失败");
            }
        } catch (Exception e) {
            log.error("保存分类失败", e);
            return R.fail("保存失败：" + e.getMessage());
        }
    }

    /**
     * 20260328-陈伟华-查询分类列表
     */
    @GetMapping("/findPage")
    public R<List<FormDesignGroup>> findPage(
            @RequestParam(required = false) String name,
            @RequestParam(required = false) String parentId,
            @RequestParam(required = false, defaultValue = "parentId asc,sortNo asc") String order) {
        try {
            List<FormDesignGroup> result = formDesignService.findAllGroups(name, parentId);
            return R.ok(result);
        } catch (Exception e) {
            log.error("查询分类失败", e);
            return R.fail("查询失败：" + e.getMessage());
        }
    }

    /**
     * 20260328-陈伟华-删除分类
     */
    @DeleteMapping("/delete")
    public R<Void> delete(@RequestParam String... id) {
        try {
            if (!LoginHelper.isAdmin()) {
                return R.fail("无权删除表单分类");
            }
            boolean result = formDesignService.deleteGroup(id);
            if (result) {
                return R.ok();
            } else {
                return R.fail("删除失败");
            }
        } catch (Exception e) {
            log.error("删除分类失败", e);
            return R.fail("删除失败：" + e.getMessage());
        }
    }

    /**
     * 20260328-陈伟华-查询分类树
     */
    @GetMapping("/treeData")
    public R<List<Map<String, Object>>> treeData() {
        try {
            List<Map<String, Object>> result = formDesignService.findGroupTree();
            return R.ok(result);
        } catch (Exception e) {
            log.error("查询分类树失败", e);
            return R.fail("查询失败：" + e.getMessage());
        }
    }

    /**
     * 20260328-陈伟华-查询指标分类树（启动开关=1的表单所在分类）
     */
    @GetMapping("/treeIndexData")
    public R<List<Map<String, Object>>> treeIndexData() {
        try {
            List<Map<String, Object>> result = formDesignService.findGroupTreeIndex();
            return R.ok(result);
        } catch (Exception e) {
            log.error("查询指标分类树失败", e);
            return R.fail("查询失败：" + e.getMessage());
        }
    }

    /**
     * 20260328-陈伟华-查询用户关注的分类树
     */
    @GetMapping("/treeDataMyInterest")
    public R<List<Map<String, Object>>> treeDataMyInterest() {
        try {
            String userId = LoginHelper.getUserIdStr();
            List<Map<String, Object>> result = formDesignService.findGroupTreeMyInterest(userId);
            return R.ok(result);
        } catch (Exception e) {
            log.error("查询关注分类树失败", e);
            return R.fail("查询失败：" + e.getMessage());
        }
    }
}

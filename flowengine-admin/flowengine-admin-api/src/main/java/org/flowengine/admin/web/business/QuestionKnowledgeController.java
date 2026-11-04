package org.flowengine.admin.web.business;

import cn.dev33.satoken.annotation.SaCheckLogin;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.admin.application.business.dto.QuestionKnowledgeSaveDTO;
import org.flowengine.admin.application.business.service.QuestionKnowledgeService;
import org.flowengine.common.core.domain.R;
import org.flowengine.common.satoken.utils.LoginHelper;
import org.springframework.util.StringUtils;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Map;

/**
 * 问题管理（栏目管理 / 分类管理）控制器
 * <p>
 * 20261104-chenweihua：新增，供问题管理页面栏目、分类的读写，数据来自知识库表
 * knowledge_column / knowledge_class / knowledge_column_user / knowledge_class_user。
 * 与 ApplicationSettingController 中已有的 getListColumn、getListClass（读 info_column、
 * fe_cms_category，个人设置-应用分类在用）完全独立，互不影响。
 * 统一只校验登录态，不校验权限码（权限码库中不存在，加 @SaCheckPermission 会 403）。
 *
 * @author ChenWeihua
 */
@Slf4j
@RestController("questionKnowledgeController")
@RequiredArgsConstructor
@Tag(name = "问题管理-栏目分类", description = "问题管理页面栏目与分类的读写")
public class QuestionKnowledgeController {

    private final QuestionKnowledgeService questionKnowledgeService;

    /**
     * 20261104-chenweihua：新增，栏目列表
     * 元素键：id（数值）、moduleId（字符串）、name、sort、managerAuth、userList
     * userList 元素键：userId、userName、type（1可发布 2可查看 3管理人员 4审批人员）、user{id,name}
     */
    @SaCheckLogin
    @GetMapping("/admin/questions/getKnowledgeColumnList")
    @Operation(summary = "获取知识库栏目列表")
    public R<List<Map<String, Object>>> getKnowledgeColumnList() {
        return R.ok(questionKnowledgeService.listColumns());
    }

    /**
     * 20261104-chenweihua：新增，保存栏目（id 为空新增）；users 非 null 时整体覆盖栏目人权限
     */
    @SaCheckLogin
    @PostMapping("/admin/questions/saveColumn")
    @Operation(summary = "保存知识库栏目")
    public R<Void> saveColumn(@RequestBody QuestionKnowledgeSaveDTO dto) {
        if (dto == null || !StringUtils.hasText(dto.getName()) || !StringUtils.hasText(dto.getModuleId())) {
            return R.fail("栏目名称和所属模块不能为空");
        }
        try {
            questionKnowledgeService.saveColumn(dto, currentOperator());
            return R.ok();
        } catch (Exception e) {
            log.error("保存知识库栏目失败: {}", e.getMessage(), e);
            return R.fail("保存失败");
        }
    }

    /**
     * 20261104-chenweihua：新增，软删除栏目及其人权限
     */
    @SaCheckLogin
    @GetMapping("/admin/questions/delColumn")
    @Operation(summary = "删除知识库栏目")
    public R<Void> delColumn(@RequestParam("id") Long id) {
        try {
            return questionKnowledgeService.deleteColumn(id, currentOperator()) ? R.ok() : R.fail("删除失败");
        } catch (Exception e) {
            log.error("删除知识库栏目失败: id={}", id, e);
            return R.fail("删除失败");
        }
    }

    /**
     * 20261104-chenweihua：新增，分类列表
     * 元素键：id（数值）、columnId（数值，可为 null）、columnName、moduleId（字符串）、name、sort、
     * managerAuth、userList（结构同栏目）
     */
    @SaCheckLogin
    @GetMapping("/admin/questions/getKnowledgeClassList")
    @Operation(summary = "获取知识库分类列表")
    public R<List<Map<String, Object>>> getKnowledgeClassList() {
        return R.ok(questionKnowledgeService.listClasses());
    }

    /**
     * 20261104-chenweihua：新增，保存分类（id 为空新增）；users 非 null 时整体覆盖分类人权限
     * 所属栏目（columnId）与所属模块（moduleId）均非必填，只校验名称
     */
    @SaCheckLogin
    @PostMapping("/admin/questions/saveClass")
    @Operation(summary = "保存知识库分类")
    public R<Void> saveClass(@RequestBody QuestionKnowledgeSaveDTO dto) {
        if (dto == null || !StringUtils.hasText(dto.getName())) {
            return R.fail("分类名称不能为空");
        }
        try {
            questionKnowledgeService.saveClass(dto, currentOperator());
            return R.ok();
        } catch (Exception e) {
            log.error("保存知识库分类失败: {}", e.getMessage(), e);
            return R.fail("保存失败");
        }
    }

    /**
     * 20261104-chenweihua：新增，软删除分类及其人权限
     */
    @SaCheckLogin
    @GetMapping("/admin/questions/delClass")
    @Operation(summary = "删除知识库分类")
    public R<Void> delClass(@RequestParam("id") Long id) {
        try {
            return questionKnowledgeService.deleteClass(id, currentOperator()) ? R.ok() : R.fail("删除失败");
        } catch (Exception e) {
            log.error("删除知识库分类失败: id={}", id, e);
            return R.fail("删除失败");
        }
    }

    /** 当前登录用户名，取不到时回落为 admin（仅用于 create_by / update_by 落库） */
    private String currentOperator() {
        try {
            String username = LoginHelper.getUsername();
            return StringUtils.hasText(username) ? username : "admin";
        } catch (Exception e) {
            return "admin";
        }
    }
}

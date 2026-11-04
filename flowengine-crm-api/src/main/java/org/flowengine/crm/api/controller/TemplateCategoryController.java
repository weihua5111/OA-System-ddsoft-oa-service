package org.flowengine.crm.api.controller;

import cn.dev33.satoken.annotation.SaCheckPermission;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.domain.R;
import org.flowengine.crm.api.vo.CrmTemplateCategoryVO;
import org.flowengine.crm.api.vo.PageResultVO;
import org.flowengine.crm.application.cmd.TemplateCategoryCmd;
import org.flowengine.crm.application.service.TemplateCategoryApplicationService;
import org.flowengine.crm.domain.common.PageResult;
import org.flowengine.crm.domain.query.TemplateCategoryQuery;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * 模板分类接口（BP-07）。
 *
 * <p>20261102-chenweihua：短信模板与邮件模板的分类管理面板是原型里
 * 两个同构的内嵌对话框 ⇒ 共用一个端点集，靠 {@code categoryType} 区分渠道。
 *
 * <p>Controller 只做参数接收 → 转发 → 组装返回，不写业务规则（规范 R5）。
 */
@Slf4j
@RestController("crmTemplateCategoryController")
@RequestMapping("/crm/template-category")
@RequiredArgsConstructor
public class TemplateCategoryController {

    private final TemplateCategoryApplicationService categoryService;

    /**
     * 分类分页。
     *
     * <p>20261104-chenweihua：契约 §4.9.2 早就约定了这个端点，此前一直没实现 ——
     * 前端 createCrudApi 展开出来的 page 打到这里会 404（业务 404）。
     * {@code categoryType} 必传：短信与邮件的分类在同一张表里，不带渠道过滤会把两边混在一起。
     */
    @SaCheckPermission("crm:template-category:list")
    @GetMapping("/page")
    public R<PageResultVO<CrmTemplateCategoryVO>> page(@RequestParam(defaultValue = "1") int pageNum,
                                                       @RequestParam(defaultValue = "10") int pageSize,
                                                       TemplateCategoryQuery query) {
        PageResult<CrmTemplateCategoryVO> result = categoryService.page(pageNum, pageSize, query);
        return R.ok(PageResultVO.of(result.getRows(), result.getTotal(), result.getPageNum(), result.getPageSize()));
    }

    /**
     * 分类列表。
     *
     * <p>20261102-chenweihua：不分页 —— 分类管理面板是弹窗里的表格，
     * 分类是主数据条数有限，一次给完比翻页省事。
     */
    @SaCheckPermission("crm:template-category:list")
    @GetMapping("/list")
    public R<List<CrmTemplateCategoryVO>> list(TemplateCategoryQuery query) {
        return R.ok(categoryService.list(query));
    }

    /** 分类详情 */
    @SaCheckPermission("crm:template-category:query")
    @GetMapping("/{id}")
    public R<CrmTemplateCategoryVO> detail(@PathVariable Long id) {
        return R.ok(categoryService.detail(id));
    }

    /** 新建分类 */
    @SaCheckPermission("crm:template-category:add")
    @PostMapping
    public R<String> create(@RequestBody TemplateCategoryCmd cmd) {
        // 必须用 R.ok("操作成功", String.valueOf(id))，不能 R.ok(String.valueOf(id))：
        // 后者会命中 R.ok(String msg) 重载，把 ID 塞进 msg、data 仍是 null。
        return R.ok("操作成功", String.valueOf(categoryService.create(cmd)));
    }

    /** 修改分类 */
    @SaCheckPermission("crm:template-category:edit")
    @PostMapping("/update")
    public R<Void> update(@RequestBody TemplateCategoryCmd cmd) {
        categoryService.update(cmd);
        return R.ok();
    }

    /** 删除分类 */
    @SaCheckPermission("crm:template-category:remove")
    @PostMapping("/{id}/remove")
    public R<Void> remove(@PathVariable Long id) {
        categoryService.remove(id);
        return R.ok();
    }
}

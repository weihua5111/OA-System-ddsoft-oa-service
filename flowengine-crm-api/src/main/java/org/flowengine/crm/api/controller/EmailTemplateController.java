package org.flowengine.crm.api.controller;

import cn.dev33.satoken.annotation.SaCheckPermission;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.domain.R;
import org.flowengine.crm.api.vo.CrmEmailTemplateVO;
import org.flowengine.crm.api.vo.PageResultVO;
import org.flowengine.crm.application.cmd.EmailTemplateCmd;
import org.flowengine.crm.application.service.EmailTemplateApplicationService;
import org.flowengine.crm.domain.common.PageResult;
import org.flowengine.crm.domain.query.EmailTemplateQuery;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * 邮件模板接口（BP-07）。
 *
 * <p>20261102-chenweihua：Controller 只做参数接收 → 转发 → 组装返回，不写业务规则（规范 R5）。
 */
@Slf4j
@RestController("crmEmailTemplateController")
@RequestMapping("/crm/email-template")
@RequiredArgsConstructor
public class EmailTemplateController {

    private final EmailTemplateApplicationService templateService;

    /** 邮件模板分页列表 */
    @SaCheckPermission("crm:email-template:list")
    @GetMapping("/page")
    public R<PageResultVO<CrmEmailTemplateVO>> page(@RequestParam(defaultValue = "1") int pageNum,
                                                     @RequestParam(defaultValue = "10") int pageSize,
                                                     EmailTemplateQuery query) {
        PageResult<CrmEmailTemplateVO> result = templateService.page(pageNum, pageSize, query);
        return R.ok(PageResultVO.of(result.getRows(), result.getTotal(), result.getPageNum(), result.getPageSize()));
    }

    /** 邮件模板列表（下拉选择用） */
    @SaCheckPermission("crm:email-template:list")
    @GetMapping("/list")
    public R<List<CrmEmailTemplateVO>> list(EmailTemplateQuery query) {
        return R.ok(templateService.list(query));
    }

    /** 模板库选择面板用的选项列表（带所属分类列） */
    @SaCheckPermission("crm:email-template:list")
    @GetMapping("/options")
    public R<List<CrmEmailTemplateVO>> options() {
        return R.ok(templateService.options());
    }

    /** 邮件模板详情 */
    @SaCheckPermission("crm:email-template:query")
    @GetMapping("/{id}")
    public R<CrmEmailTemplateVO> detail(@PathVariable Long id) {
        return R.ok(templateService.detail(id));
    }

    /** 新建邮件模板 */
    @SaCheckPermission("crm:email-template:add")
    @PostMapping
    public R<String> create(@RequestBody EmailTemplateCmd cmd) {
        return R.ok("操作成功", String.valueOf(templateService.create(cmd)));
    }

    /** 修改邮件模板 */
    @SaCheckPermission("crm:email-template:edit")
    @PostMapping("/update")
    public R<Void> update(@RequestBody EmailTemplateCmd cmd) {
        templateService.update(cmd);
        return R.ok();
    }

    /** 删除邮件模板 */
    @SaCheckPermission("crm:email-template:remove")
    @PostMapping("/{id}/remove")
    public R<Void> remove(@PathVariable Long id) {
        templateService.remove(id);
        return R.ok();
    }
}

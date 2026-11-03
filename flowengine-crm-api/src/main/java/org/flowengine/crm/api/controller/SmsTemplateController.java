package org.flowengine.crm.api.controller;

import cn.dev33.satoken.annotation.SaCheckPermission;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.domain.R;
import org.flowengine.crm.api.vo.CrmSmsTemplateVO;
import org.flowengine.crm.api.vo.PageResultVO;
import org.flowengine.crm.application.cmd.SmsTemplateCmd;
import org.flowengine.crm.application.service.SmsTemplateApplicationService;
import org.flowengine.crm.domain.common.PageResult;
import org.flowengine.crm.domain.query.SmsTemplateQuery;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * 短信模板接口（BP-07）。
 *
 * <p>20261102-chenweihua：Controller 只做参数接收 → 转发 → 组装返回，不写业务规则（规范 R5）。
 */
@Slf4j
@RestController("crmSmsTemplateController")
@RequestMapping("/crm/sms-template")
@RequiredArgsConstructor
public class SmsTemplateController {

    private final SmsTemplateApplicationService templateService;

    /** 短信模板分页列表 */
    @SaCheckPermission("crm:sms-template:list")
    @GetMapping("/page")
    public R<PageResultVO<CrmSmsTemplateVO>> page(@RequestParam(defaultValue = "1") int pageNum,
                                                  @RequestParam(defaultValue = "10") int pageSize,
                                                  SmsTemplateQuery query) {
        PageResult<CrmSmsTemplateVO> result = templateService.page(pageNum, pageSize, query);
        return R.ok(PageResultVO.of(result.getRows(), result.getTotal(), result.getPageNum(), result.getPageSize()));
    }

    /** 短信模板列表（下拉选择用） */
    @SaCheckPermission("crm:sms-template:list")
    @GetMapping("/list")
    public R<List<CrmSmsTemplateVO>> list(SmsTemplateQuery query) {
        return R.ok(templateService.list(query));
    }

    /**
     * 模板库选择面板用的选项列表。
     *
     * <p>20261102-chenweihua：原型《从短信模板库选择》面板的列是
     * 模板内容 / 所属分类 / 操作，所以这里给的是带分类名的 VO。
     */
    @SaCheckPermission("crm:sms-template:list")
    @GetMapping("/options")
    public R<List<CrmSmsTemplateVO>> options() {
        return R.ok(templateService.options());
    }

    /** 短信模板详情 */
    @SaCheckPermission("crm:sms-template:query")
    @GetMapping("/{id}")
    public R<CrmSmsTemplateVO> detail(@PathVariable Long id) {
        return R.ok(templateService.detail(id));
    }

    /** 新建短信模板 */
    @SaCheckPermission("crm:sms-template:add")
    @PostMapping
    public R<String> create(@RequestBody SmsTemplateCmd cmd) {
        return R.ok("操作成功", String.valueOf(templateService.create(cmd)));
    }

    /** 修改短信模板 */
    @SaCheckPermission("crm:sms-template:edit")
    @PostMapping("/update")
    public R<Void> update(@RequestBody SmsTemplateCmd cmd) {
        templateService.update(cmd);
        return R.ok();
    }

    /** 删除短信模板 */
    @SaCheckPermission("crm:sms-template:remove")
    @PostMapping("/{id}/remove")
    public R<Void> remove(@PathVariable Long id) {
        templateService.remove(id);
        return R.ok();
    }
}

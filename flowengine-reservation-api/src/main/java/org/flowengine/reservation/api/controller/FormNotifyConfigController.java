package org.flowengine.reservation.api.controller;

import cn.dev33.satoken.annotation.SaCheckPermission;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.domain.R;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.reservation.api.vo.PageResultVO;
import org.flowengine.reservation.application.service.FormNotifyConfigApplicationService;
import org.flowengine.reservation.domain.entity.FeRsvFormDef;
import org.flowengine.reservation.domain.entity.FeRsvNotifyTpl;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * 表单与通知配置接口。
 * 20261007-chenweihua：路径挂 /reservation/form/** 与 /reservation/notify/**，
 * 权限码 reservation:config:form:* / reservation:config:notify:*。
 */
@Slf4j
@RestController
@RequestMapping("/reservation")
@RequiredArgsConstructor
public class FormNotifyConfigController {

    private final FormNotifyConfigApplicationService config;

    // ===== 三段表单 =====

    /** 查某服务的全部表单定义 */
    @SaCheckPermission("reservation:config:form:list")
    @GetMapping("/form/{serviceId}")
    public R<List<FeRsvFormDef>> listForms(@PathVariable String serviceId) {
        return R.ok(config.listForms(parseId(serviceId)));
    }

    /** 取某服务某类型的当前表单。路径带 type/ 前缀，与按 serviceId 列全部的 /form/{serviceId} 区分开 */
    @SaCheckPermission("reservation:config:form:query")
    @GetMapping("/form/{serviceId}/type/{formType}")
    public R<FeRsvFormDef> getForm(@PathVariable String serviceId, @PathVariable String formType) {
        return R.ok(config.getForm(parseId(serviceId), formType));
    }

    /**
     * 取某服务某类型某版本的表单快照，用于还原订单下单当时的表单。
     *
     * <p>历史订单必须走这个接口而不是当前表单：管理员改过表单后，
     * 按当前定义渲染会与用户当时填的数据对不上，缺字段直接报错。
     *
     * <p>路径写成 {@code /form/{serviceId}/version/{formType}/{version}} 而非更短的同形路径：
     * Spring 按段匹配路径变量，段数相同且形状相同的两个路径会互相抢匹配，
     * 一旦抢中表现为「明明调了 A 接口却进了 B」，排查成本远高于多写一个词。
     */
    @SaCheckPermission("reservation:config:form:query")
    @GetMapping("/form/{serviceId}/version/{formType}/{version}")
    public R<FeRsvFormDef> getFormVersion(@PathVariable String serviceId,
                                           @PathVariable String formType,
                                           @PathVariable Integer version) {
        return R.ok(config.getFormVersion(parseId(serviceId), formType, version));
    }

    /** 保存表单定义（formContent 变化时自动升版本） */
    @SaCheckPermission("reservation:config:form:edit")
    @PostMapping("/form")
    public R<String> saveForm(@RequestBody FeRsvFormDef formDef) {
        return R.ok(String.valueOf(config.saveForm(formDef)));
    }

    /** 删除表单定义 */
    @SaCheckPermission("reservation:config:form:remove")
    @DeleteMapping("/form/{id}")
    public R<Void> removeForm(@PathVariable String id) {
        config.deleteForm(parseId(id));
        return R.ok();
    }

    /**
     * 表单定义分页列表（后台管理页，§1.4 冻结 /reservation/form/page）。
     * 与上面的按服务查全部（/form/{serviceId}）不同：这里是跨服务的分页检索，
     * 管理页需要在不知道 serviceId 的情况下翻页浏览所有表单定义。
     */
    @SaCheckPermission("reservation:config:form:list")
    @GetMapping("/form/page")
    public R<PageResultVO<FeRsvFormDef>> pageForms(@RequestParam(defaultValue = "1") Integer pageNum,
                                                  @RequestParam(defaultValue = "20") Integer pageSize,
                                                  @RequestParam(required = false) Long serviceId,
                                                  @RequestParam(required = false) String formType,
                                                  @RequestParam(required = false) String keyword) {
        return R.ok(config.pageForms(pageNum, pageSize, serviceId, formType, keyword));
    }

    /**
     * 保存表单定义（§1.4 冻结 /reservation/form/save）。
     * 与 /form（按服务+类型）区别：这是 AdminCrud 通用保存入口，按 id 判新增/更新。
     */
    @SaCheckPermission("reservation:config:form:edit")
    @PostMapping("/form/save")
    public R<String> saveFormAlias(@RequestBody FeRsvFormDef formDef) {
        return R.ok(String.valueOf(config.saveForm(formDef)));
    }

    /**
     * 删除表单定义（§1.4 冻结 /reservation/form/remove，前端以 POST 体 {id} 提交）。
     */
    @SaCheckPermission("reservation:config:form:remove")
    @PostMapping("/form/remove")
    public R<Void> removeFormAlias(@RequestBody FeRsvFormDef formDef) {
        if (formDef == null || formDef.getId() == null) {
            throw new ServiceException("表单定义主键不能为空");
        }
        config.deleteForm(formDef.getId());
        return R.ok();
    }

    // ===== 通知模板 =====

    /** 查某事件的生效模板（服务级覆盖全局模板，已按渠道去重） */
    @SaCheckPermission("reservation:config:notify:list")
    @GetMapping("/notify/templates")
    public R<List<FeRsvNotifyTpl>> listTemplates(@RequestParam(required = false) Long serviceId,
                                                 @RequestParam String eventKey) {
        return R.ok(config.listNotifyTemplates(serviceId, eventKey));
    }

    /** 查某服务的全部通知模板。路径用 /notify/all-templates，与 /notify/templates 区分开 */
    @SaCheckPermission("reservation:config:notify:list")
    @GetMapping("/notify/all-templates")
    public R<List<FeRsvNotifyTpl>> listAllTemplates(@RequestParam(required = false) Long serviceId) {
        return R.ok(config.listAllNotifyTemplates(serviceId));
    }

    /** 保存通知模板 */
    @SaCheckPermission("reservation:config:notify:edit")
    @PostMapping("/notify/template")
    public R<String> saveTemplate(@RequestBody FeRsvNotifyTpl tpl) {
        return R.ok(String.valueOf(config.saveNotifyTemplate(tpl)));
    }

    /** 删除通知模板 */
    @SaCheckPermission("reservation:config:notify:remove")
    @DeleteMapping("/notify/template/{id}")
    public R<Void> removeTemplate(@PathVariable String id) {
        config.deleteNotifyTemplate(parseId(id));
        return R.ok();
    }

    private static Long parseId(String raw) {
        if (raw == null || raw.isBlank()) {
            throw new ServiceException("ID 不能为空");
        }
        try {
            return Long.valueOf(raw.trim());
        } catch (NumberFormatException e) {
            throw new ServiceException("ID 格式错误：" + raw);
        }
    }
}

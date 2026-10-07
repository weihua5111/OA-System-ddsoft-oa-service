package org.flowengine.reservation.api.controller;

import cn.dev33.satoken.annotation.SaCheckPermission;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.domain.R;
import org.flowengine.reservation.api.vo.PageResultVO;
import org.flowengine.reservation.application.service.ServiceConfigApplicationService;
import org.flowengine.reservation.domain.entity.FeRsvService;
import org.flowengine.reservation.domain.entity.FeRsvServiceRule;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * 服务配置接口。
 * 20261007-chenweihua：路径挂 /reservation/service/**，权限码 reservation:config:service:*。
 * 分页参数 pageNum/pageSize 从 1 开始，与 P0 冻结契约一致。
 */
@Slf4j
@RestController
@RequestMapping("/reservation/service")
@RequiredArgsConstructor
public class ServiceConfigController {

    private final ServiceConfigApplicationService service;

    /** 服务分页列表（管理端） */
    @SaCheckPermission("reservation:config:service:list")
    @GetMapping("/page")
    public R<PageResultVO<FeRsvService>> page(@RequestParam(defaultValue = "1") Integer pageNum,
                                              @RequestParam(defaultValue = "20") Integer pageSize,
                                              @RequestParam(required = false) Long sceneId,
                                              @RequestParam(required = false) String bizForm,
                                              @RequestParam(required = false) String status,
                                              @RequestParam(required = false) String keyword) {
        return R.ok(service.page(pageNum, pageSize, sceneId, bizForm, status, keyword));
    }

    /** 按场景列已发布服务（前台选服务用） */
    @SaCheckPermission("reservation:config:service:list")
    @GetMapping("/published")
    public R<List<FeRsvService>> published(@RequestParam(required = false) Long sceneId) {
        return R.ok(service.listPublished(sceneId));
    }

    /** 取服务详情 */
    @SaCheckPermission("reservation:config:service:query")
    @GetMapping("/{id}")
    public R<FeRsvService> get(@PathVariable String id) {
        return R.ok(service.getById(parseId(id)));
    }

    /** 新增服务 */
    @SaCheckPermission("reservation:config:service:add")
    @PostMapping
    public R<String> add(@RequestBody FeRsvService entity) {
        // 返回字符串而非 Long：雪花 ID 是 19 位，JS Number 安全整数只有 16 位，
        // 返回数字会被前端 JSON 解析静默截断末位
        return R.ok(String.valueOf(service.insert(entity)));
    }

    /** 修改服务 */
    @SaCheckPermission("reservation:config:service:edit")
    @PutMapping
    public R<Void> edit(@RequestBody FeRsvService entity) {
        service.update(entity);
        return R.ok();
    }

    /** 删除服务 */
    @SaCheckPermission("reservation:config:service:remove")
    @DeleteMapping("/{id}")
    public R<Void> remove(@PathVariable String id) {
        service.deleteById(parseId(id));
        return R.ok();
    }

    /** 发布服务 */
    @SaCheckPermission("reservation:config:service:publish")
    @PostMapping("/{id}/publish")
    public R<Void> publish(@PathVariable String id) {
        service.publish(parseId(id));
        return R.ok();
    }

    /** 下架服务 */
    @SaCheckPermission("reservation:config:service:publish")
    @PostMapping("/{id}/offline")
    public R<Void> offline(@PathVariable String id) {
        service.offline(parseId(id));
        return R.ok();
    }

    // ===== 服务规则 =====

    /** 查某服务的全部规则 */
    @SaCheckPermission("reservation:config:service:query")
    @GetMapping("/{id}/rules")
    public R<List<FeRsvServiceRule>> rules(@PathVariable String id) {
        return R.ok(service.listRules(parseId(id)));
    }

    /** 保存服务规则（新增或更新） */
    @SaCheckPermission("reservation:config:service:edit")
    @PostMapping("/rule")
    public R<String> saveRule(@RequestBody FeRsvServiceRule rule) {
        return R.ok(String.valueOf(service.saveRule(rule)));
    }

    /** 删除服务规则 */
    @SaCheckPermission("reservation:config:service:remove")
    @DeleteMapping("/rule/{id}")
    public R<Void> removeRule(@PathVariable String id) {
        service.deleteRule(parseId(id));
        return R.ok();
    }

    /**
     * 字符串转 Long，非法格式直接给出可读报错。
     * 不静默返回 null：那样上层会报「主键不能为空」，把「ID 格式错了」误导成「没传 ID」。
     */
    private static Long parseId(String raw) {
        if (raw == null || raw.isBlank()) {
            throw new IllegalArgumentException("ID 不能为空");
        }
        try {
            return Long.valueOf(raw.trim());
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException("ID 格式错误：" + raw);
        }
    }
}

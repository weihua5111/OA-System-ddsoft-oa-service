package org.flowengine.reservation.api.controller;

import cn.dev33.satoken.annotation.SaCheckPermission;
import lombok.Data;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.domain.R;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.reservation.application.service.ResourceTagApplicationService;
import org.flowengine.reservation.domain.entity.FeRsvResourceTag;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * 资源标签接口。
 * 20261007-chenweihua：路径挂 /reservation/resource-tag/**，权限码
 * reservation:config:resourceTag:{list|add|edit|remove}。
 * 标签与资源同生命周期，保存为对某资源的全量替换（先删后插）。
 */
@Slf4j
@RestController
@RequestMapping("/reservation/resource-tag")
@RequiredArgsConstructor
public class ResourceTagController {

    private final ResourceTagApplicationService service;

    /** 查某资源的全部标签 */
    @SaCheckPermission("reservation:config:resourceTag:list")
    @GetMapping("/list")
    public R<List<FeRsvResourceTag>> list(@RequestParam Long resourceId) {
        return R.ok(service.listByResource(resourceId));
    }

    /** 按标签类型+值反查（派单能力匹配入口） */
    @SaCheckPermission("reservation:config:resourceTag:list")
    @GetMapping("/pair")
    public R<List<FeRsvResourceTag>> pair(@RequestParam String tagType,
                                          @RequestParam String tagValue) {
        return R.ok(service.listByPair(tagType, tagValue));
    }

    /** 全量替换某资源的标签 */
    @SaCheckPermission("reservation:config:resourceTag:edit")
    @PostMapping("/save")
    public R<Void> save(@RequestBody ResourceTagSaveRequest request) {
        if (request == null) {
            throw new ServiceException("请求体不能为空");
        }
        service.replaceByResource(request.getResourceId(), request.getTags());
        return R.ok();
    }

    /** 删除单个标签 */
    @SaCheckPermission("reservation:config:resourceTag:remove")
    @PostMapping("/remove")
    public R<Void> remove(@RequestBody FeRsvResourceTag body) {
        if (body == null || body.getId() == null) {
            throw new ServiceException("标签主键不能为空");
        }
        service.delete(body.getId());
        return R.ok();
    }

    /** 保存请求体：资源主键 + 新标签组 */
    @Data
    public static class ResourceTagSaveRequest {
        private Long resourceId;
        private List<FeRsvResourceTag> tags;
    }
}
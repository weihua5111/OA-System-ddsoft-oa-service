package org.flowengine.avue.api;

import cn.dev33.satoken.annotation.SaCheckPermission;
import lombok.RequiredArgsConstructor;
import org.flowengine.avue.application.AvueBindingService;
import org.flowengine.avue.application.dto.AvueBindingVO;
import org.flowengine.common.core.domain.R;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * 20261003-chenweihua：绑定配置读写（表格 ↔ 表单 / 流程步骤表单）
 */
@RequiredArgsConstructor
@RestController
@RequestMapping("/avue/binding")
public class AvueBindingController {

    private final AvueBindingService bindingService;

    @SaCheckPermission("avue:config:query")
    @GetMapping("/{configId}")
    public R<AvueBindingVO> get(@PathVariable String configId) {
        return R.ok(bindingService.get(configId));
    }

    @SaCheckPermission("avue:binding:edit")
    @PutMapping("/{configId}")
    public R<Void> save(@PathVariable String configId, @RequestBody AvueBindingVO vo) {
        vo.setConfigId(configId);
        bindingService.save(vo);
        return R.ok();
    }

    /**
     * 旧系统遗留跳转（/avuetable/crud/index?formId=）用：按表单反查表格配置
     */
    @SaCheckPermission("avue:config:query")
    @GetMapping("/by-form/{formId}")
    public R<Map<String, Object>> byForm(@PathVariable String formId) {
        Map<String, Object> data = new LinkedHashMap<>(1);
        data.put("configId", bindingService.findConfigIdByFormId(formId));
        return R.ok(data);
    }
}

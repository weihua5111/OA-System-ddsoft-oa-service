package org.flowengine.web.controller;

import cn.dev33.satoken.annotation.SaIgnore;
import lombok.RequiredArgsConstructor;
import org.flowengine.common.core.utils.SpringUtils;
import org.flowengine.common.core.utils.StringUtils;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * 首页
 *
 * <p>20261018-chenweihua-安全整改（L-6）：类级 {@code @SaIgnore} 已改为方法级。
 * 首页必须匿名可访问，写在类上会让将来新增的端点默认匿名且无提示。</p>
 *
 * @author 陈伟华
 */
@RequiredArgsConstructor
@RestController
public class IndexController {

    /**
     * 访问首页，提示语
     */
    @SaIgnore
    @GetMapping("/")
    public String index() {
        return StringUtils.format("欢迎使用{}后台管理框架，请通过前端地址访问。", SpringUtils.getApplicationName());
    }

}

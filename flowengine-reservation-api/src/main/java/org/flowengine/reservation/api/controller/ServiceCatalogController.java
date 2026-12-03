package org.flowengine.reservation.api.controller;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.domain.R;
import org.flowengine.reservation.api.vo.ServiceCatalogItemVO;
import org.flowengine.reservation.application.service.ServiceCatalogApplicationService;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import cn.dev33.satoken.annotation.SaCheckLogin;

/**
 * 服务目录接口（前台广场/首页）。
 * 29。
 *
 * <p>路径挂 {@code /reservation/catalog} 而不是 {@code /reservation}：
 * 后者与服务模块的 {@code /reservation/service/**}、{@code /reservation/slot/**}
 * 等平级，挂在它上面会让「服务广场页」和「服务管理页」在路由上混作一处。
 * 手册 P2-29 只签了服务方法签名未指定路径，此处按平级独立路径取名。
 *
 * <p>权限是「登录即可」：广场是用户侧页面，
 * 外部访客预约（免登录场景）由门户侧的匿名接口承接，不走这里。
 */
@Slf4j
@RestController
@RequestMapping("/reservation/catalog")
@RequiredArgsConstructor
@SaCheckLogin
public class ServiceCatalogController {

    private final ServiceCatalogApplicationService catalogService;

    /**
     * 列服务目录。
     *
     * @param sceneId 场景主键，为空则不限
     * @param bizForm 业务形态，为空则不限
     * @param keyword 名称/编码模糊匹配，为空则不限
     * @return 目录项列表
     */
    @GetMapping("/list")
    public R<List<ServiceCatalogItemVO>> list(@RequestParam(required = false) Long sceneId,
                                              @RequestParam(required = false) String bizForm,
                                              @RequestParam(required = false) String keyword) {
        return R.ok(catalogService.list(sceneId, bizForm, keyword));
    }
}

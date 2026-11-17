package org.flowengine.partner.api.controller;

import cn.dev33.satoken.annotation.SaCheckPermission;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.mybatis.core.page.TableDataInfo;
import org.flowengine.partner.application.service.FePartnerPortalCourseService;
import org.flowengine.partner.domain.common.PageResult;
import org.flowengine.partner.domain.entity.FePartnerPortalCourse;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * 门户课程目录接口（契约 05 卷 §5.6：/partner/portal/course，只读 catalog 仅 list 端点）。
 *
 * <p>20261116-chenweihua：Controller 只接收 → 转发 → 组装返回。list 直接返回 TableDataInfo（顶层 rows）。
 * 课程目录是附录 A.100.14 定义的资源（PvPortalTraining.vue 报名选课消费），提供只读 list；
 * §5.6 端点枚举仅列 inquiry/order/enrollment，course/list 为目录展示补充（§5.13）。
 * 权限段 partner:portal:list（门户域统一段，菜单迁移随收尾批补）。</p>
 */
@Slf4j
@RestController("partnerPortalCourseController")
@RequestMapping("/partner/portal/course")
@RequiredArgsConstructor
public class FePartnerPortalCourseController {

    private final FePartnerPortalCourseService courseService;

    @SaCheckPermission("partner:portal:list")
    @GetMapping("/list")
    public TableDataInfo<FePartnerPortalCourse> list(@RequestParam(defaultValue = "1") int pageNum,
                                                     @RequestParam(defaultValue = "10") int pageSize) {
        PageResult<FePartnerPortalCourse> result = courseService.page(pageNum, pageSize);
        return new TableDataInfo<>(result.getRows(), result.getTotal());
    }
}

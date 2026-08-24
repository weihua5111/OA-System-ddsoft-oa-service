package org.flowengine.admin.web.community.controller;

import cn.dev33.satoken.annotation.SaCheckLogin;
import com.baomidou.mybatisplus.core.metadata.IPage;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.domain.R;
import org.flowengine.admin.application.community.service.IPointsService;
import org.flowengine.admin.application.community.vo.PointsAccountVO;
import org.flowengine.admin.application.community.vo.PointsRecordVO;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * 积分管理 Controller
 *
 * @author 陈伟华
 */
@Slf4j
@RestController("fePointsController")
@RequestMapping("/fe/community/points")
@RequiredArgsConstructor
@Tag(name = "积分管理", description = "积分账户与积分流水")
public class PointsController {

    private final IPointsService pointsService;

    @Operation(summary = "获取当前用户积分账户")
    @SaCheckLogin
    @GetMapping("/account")
    public R<PointsAccountVO> getMyAccount() {
        return R.ok(pointsService.getMyAccount());
    }

    @Operation(summary = "获取当前用户积分流水分页")
    @SaCheckLogin
    @GetMapping("/records")
    public R<IPage<PointsRecordVO>> listMyRecords(
            @RequestParam(defaultValue = "1") int pageNo,
            @RequestParam(defaultValue = "20") int pageSize) {
        return R.ok(pointsService.listMyRecords(pageNo, pageSize));
    }
}
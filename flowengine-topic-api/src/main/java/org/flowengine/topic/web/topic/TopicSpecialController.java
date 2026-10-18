package org.flowengine.topic.web.topic;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.domain.R;
import org.flowengine.common.satoken.utils.LoginHelper;
import org.flowengine.topic.application.topic.service.TopicSpecialApplicationService;
import org.flowengine.topic.domain.model.topic.entity.TopicSpecial;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * 20260329-陈伟建-信息专题 Controller
 */
@Slf4j
@RestController
@RequiredArgsConstructor
@RequestMapping("/topic/special")
public class TopicSpecialController {

    private final TopicSpecialApplicationService specialService;

    @GetMapping("/list")
    public R<List<TopicSpecial>> list(
            @RequestParam(required = false) String name,
            @RequestParam(required = false) String type) {
        try {
            return R.ok(specialService.list(name, type));
        } catch (Exception e) {
            log.error("查询信息专题列表失败", e);
            return R.fail("查询失败: " + e.getMessage());
        }
    }

    @GetMapping("/detail/{id}")
    public R<TopicSpecial> detail(@PathVariable String id) {
        try {
            TopicSpecial special = specialService.getById(id);
            if (special == null) {
                return R.fail("记录不存在");
            }
            return R.ok(special);
        } catch (Exception e) {
            log.error("查询信息专题详情失败", e);
            return R.fail("查询失败: " + e.getMessage());
        }
    }

    // R2-F-17：全局信息专题位配置无已注册权限点，按规范用管理员内联守卫
    @PostMapping
    public R<Void> save(@RequestBody TopicSpecial special) {
        try {
            if (!LoginHelper.isAdmin()) {
                return R.fail("仅管理员可维护信息专题配置");
            }
            String userId = LoginHelper.getUserIdStr();
            specialService.save(special, userId);
            return R.ok();
        } catch (Exception e) {
            log.error("保存信息专题失败", e);
            return R.fail("保存失败: " + e.getMessage());
        }
    }

    @DeleteMapping("/{id}")
    public R<Void> delete(@PathVariable String id) {
        try {
            if (!LoginHelper.isAdmin()) {
                return R.fail("仅管理员可维护信息专题配置");
            }
            if (!specialService.delete(id)) {
                return R.fail("记录不存在");
            }
            return R.ok();
        } catch (Exception e) {
            log.error("删除信息专题失败", e);
            return R.fail("删除失败: " + e.getMessage());
        }
    }
}

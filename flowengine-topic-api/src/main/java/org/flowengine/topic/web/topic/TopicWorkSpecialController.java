package org.flowengine.topic.web.topic;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.domain.R;
import org.flowengine.common.satoken.utils.LoginHelper;
import org.flowengine.topic.application.topic.service.TopicWorkSpecialApplicationService;
import org.flowengine.topic.domain.model.topic.entity.TopicWorkSpecial;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * 20260329-陈伟建-办事专题 Controller
 */
@Slf4j
@RestController
@RequiredArgsConstructor
@RequestMapping("/topic/workSpecial")
public class TopicWorkSpecialController {

    private final TopicWorkSpecialApplicationService workSpecialService;

    @GetMapping("/list")
    public R<List<TopicWorkSpecial>> list(
            @RequestParam(required = false) String name,
            @RequestParam(required = false) String type,
            @RequestParam(required = false) String classification) {
        try {
            return R.ok(workSpecialService.list(name, type, classification));
        } catch (Exception e) {
            log.error("查询办事专题列表失败", e);
            return R.fail("查询失败: " + e.getMessage());
        }
    }

    @GetMapping("/detail/{id}")
    public R<TopicWorkSpecial> detail(@PathVariable String id) {
        try {
            TopicWorkSpecial special = workSpecialService.getById(id);
            if (special == null) {
                return R.fail("记录不存在");
            }
            return R.ok(special);
        } catch (Exception e) {
            log.error("查询办事专题详情失败", e);
            return R.fail("查询失败: " + e.getMessage());
        }
    }

    // R2-F-17：全局办事专题位配置无已注册权限点，按规范用管理员内联守卫
    @PostMapping
    public R<Void> save(@RequestBody TopicWorkSpecial special) {
        try {
            if (!LoginHelper.isAdmin()) {
                return R.fail("仅管理员可维护办事专题配置");
            }
            String userId = LoginHelper.getUserIdStr();
            workSpecialService.save(special, userId);
            return R.ok();
        } catch (Exception e) {
            log.error("保存办事专题失败", e);
            return R.fail("保存失败: " + e.getMessage());
        }
    }

    @DeleteMapping("/{id}")
    public R<Void> delete(@PathVariable String id) {
        try {
            if (!LoginHelper.isAdmin()) {
                return R.fail("仅管理员可维护办事专题配置");
            }
            if (!workSpecialService.delete(id)) {
                return R.fail("记录不存在");
            }
            return R.ok();
        } catch (Exception e) {
            log.error("删除办事专题失败", e);
            return R.fail("删除失败: " + e.getMessage());
        }
    }
}

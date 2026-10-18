package org.flowengine.topic.web.topic;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.domain.R;
import org.flowengine.common.satoken.utils.LoginHelper;
import org.flowengine.topic.application.topic.service.TopicServiceTopicsApplicationService;
import org.flowengine.topic.domain.model.topic.entity.TopicServiceTopics;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * 20260329-陈伟建-服务专题 Controller
 */
@Slf4j
@RestController
@RequiredArgsConstructor
@RequestMapping("/topic/serviceTopics")
public class TopicServiceTopicsController {

    private final TopicServiceTopicsApplicationService serviceTopicsService;

    @GetMapping("/list")
    public R<List<TopicServiceTopics>> list(
            @RequestParam(required = false) String name,
            @RequestParam(required = false) String type) {
        try {
            return R.ok(serviceTopicsService.list(name, type));
        } catch (Exception e) {
            log.error("查询服务专题列表失败", e);
            return R.fail("查询失败: " + e.getMessage());
        }
    }

    @GetMapping("/detail/{id}")
    public R<TopicServiceTopics> detail(@PathVariable String id) {
        try {
            TopicServiceTopics topics = serviceTopicsService.getById(id);
            if (topics == null) {
                return R.fail("记录不存在");
            }
            return R.ok(topics);
        } catch (Exception e) {
            log.error("查询服务专题详情失败", e);
            return R.fail("查询失败: " + e.getMessage());
        }
    }

    // R2-F-17：全局服务专题位配置无已注册权限点，按规范用管理员内联守卫
    @PostMapping
    public R<Void> save(@RequestBody TopicServiceTopics topics) {
        try {
            if (!LoginHelper.isAdmin()) {
                return R.fail("仅管理员可维护服务专题配置");
            }
            String userId = LoginHelper.getUserIdStr();
            serviceTopicsService.save(topics, userId);
            return R.ok();
        } catch (Exception e) {
            log.error("保存服务专题失败", e);
            return R.fail("保存失败: " + e.getMessage());
        }
    }

    @DeleteMapping("/{id}")
    public R<Void> delete(@PathVariable String id) {
        try {
            if (!LoginHelper.isAdmin()) {
                return R.fail("仅管理员可维护服务专题配置");
            }
            if (!serviceTopicsService.delete(id)) {
                return R.fail("记录不存在");
            }
            return R.ok();
        } catch (Exception e) {
            log.error("删除服务专题失败", e);
            return R.fail("删除失败: " + e.getMessage());
        }
    }
}

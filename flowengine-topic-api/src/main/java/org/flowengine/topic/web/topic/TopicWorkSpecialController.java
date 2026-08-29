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

    @PostMapping
    public R<Void> save(@RequestBody TopicWorkSpecial special) {
        try {
            String userId = String.valueOf(LoginHelper.getUserId());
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

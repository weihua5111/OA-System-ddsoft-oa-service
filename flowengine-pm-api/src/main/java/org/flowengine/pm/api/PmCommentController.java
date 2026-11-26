package org.flowengine.pm.api;

import cn.dev33.satoken.annotation.SaCheckPermission;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.domain.R;
import org.flowengine.pm.application.PmCommentApplicationService;
import org.flowengine.pm.domain.model.entity.PmComment;
import org.springframework.web.bind.annotation.*;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * 多态评论接口（20261127-chenweihua，契约 05 §19）
 */
@Slf4j
@RequiredArgsConstructor
@RestController
@RequestMapping("/pm/comment")
public class PmCommentController {

    private static final ObjectMapper MAPPER = new ObjectMapper().registerModule(new com.fasterxml.jackson.datatype.jsr310.JavaTimeModule()).disable(com.fasterxml.jackson.databind.SerializationFeature.WRITE_DATES_AS_TIMESTAMPS);

    private final PmCommentApplicationService commentService;

    @SaCheckPermission("pm:comment:query")
    @GetMapping("/list")
    public R<List<PmComment>> list(@RequestParam String targetType, @RequestParam String targetId) {
        Long tid = PmIds.parse(targetId);
        if (tid == null) {
            return R.fail("目标ID格式错误");
        }
        return R.ok(commentService.list(targetType, tid));
    }

    @SaCheckPermission("pm:comment:add")
    @PostMapping
    public R<String> add(@RequestBody Map<String, Object> body) {
        // mentions 是 userId 数组，实体上为逗号串，先摘出解析再绑定
        List<Long> mentions = toIds(body.remove("mentions"));
        PmComment entity = MAPPER.convertValue(body, PmComment.class);
        return R.ok("成功", String.valueOf(commentService.insert(entity, mentions)));
    }

    @SaCheckPermission("pm:comment:remove")
    @DeleteMapping("/{ids}")
    public R<Void> remove(@PathVariable String ids) {
        List<Long> idList = PmIds.parseList(ids);
        if (idList.isEmpty()) {
            return R.fail("请选择要删除的评论");
        }
        commentService.delete(idList);
        return R.ok();
    }

    private List<Long> toIds(Object o) {
        List<Long> out = new ArrayList<>();
        if (o instanceof List<?> list) {
            for (Object item : list) {
                Long id = PmIds.parse(String.valueOf(item));
                if (id != null) {
                    out.add(id);
                }
            }
        }
        return out;
    }
}
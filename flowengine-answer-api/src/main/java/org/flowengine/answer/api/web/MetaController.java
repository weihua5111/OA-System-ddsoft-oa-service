package org.flowengine.answer.api.web;

import lombok.RequiredArgsConstructor;
import org.flowengine.answer.application.dto.CategoryVO;
import org.flowengine.answer.application.dto.TagVO;
import org.flowengine.answer.application.service.MetaApplicationService;
import org.flowengine.common.core.domain.R;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import cn.dev33.satoken.annotation.SaCheckLogin;

/**
 * 问答元数据接口（Task 10，设计书 §4.3）。
 * Controller 零业务——只接收→转发→组装。
 * 接口层只依赖 application 服务（ArchUnit R5），不直连 infrastructure。
 *
 * <p>权限口径（控制器裁决）：元数据属交互端点，不挂 @SaCheckPermission，靠 Sa-Token 全局登录校验。
 * 实体 Long id 经全局 write-numbers-as-strings 序列化为字符串，前端无精度丢失。
 */
@RestController("answerMetaController")
@RequestMapping("/answer/meta")
@RequiredArgsConstructor
@SaCheckLogin
public class MetaController {

    private final MetaApplicationService metaApplicationService;

    /** 启用分类（发布问题下拉，sort 升序） */
    @GetMapping("/category/list")
    public R<List<CategoryVO>> listCategories() {
        return R.ok(metaApplicationService.enabledCategories());
    }

    /** 热门标签（use_count 降序前 20） */
    @GetMapping("/tag/hot")
    public R<List<TagVO>> hotTags() {
        return R.ok(metaApplicationService.hotTags());
    }
}

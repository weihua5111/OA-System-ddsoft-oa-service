package org.flowengine.answer.api.web;

import cn.dev33.satoken.annotation.SaCheckPermission;
import org.flowengine.answer.api.vo.PageResultVO;
import org.flowengine.common.core.domain.R;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.Collections;

/**
 * 20261126-chenweihua：问答问题接口——骨架壳，待 Task 10 填实。
 * <b>本类当前为限时占位空壳，仅允许存在到 Task 10（管理端与控制器）交付为止</b>，
 * 届时按设计书 §4 补全 list/detail/similar/publish/update/delete/like/collect/close/my 全部端点，
 * 交付前必须全部填实，禁止带空壳上线。
 *
 * <p>接口层只依赖 application 服务（ArchUnit R5），不直连 infrastructure。
 */
@RestController("answerQuestionController")
@RequestMapping("/answer/question")
public class QuestionController {

    /** 问题广场分页列表——骨架占位：暂返回空页，Task 10 接 QuestionApplicationService.page */
    @SaCheckPermission("answer:question:list")
    @GetMapping("/list")
    public R<PageResultVO<Object>> list(@RequestParam(defaultValue = "1") Integer pageNum,
                                        @RequestParam(defaultValue = "10") Integer pageSize) {
        return R.ok(PageResultVO.of(Collections.emptyList(), 0L, pageNum, pageSize));
    }
}
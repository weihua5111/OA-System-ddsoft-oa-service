package org.flowengine.admin.web.business;

import cn.dev33.satoken.annotation.SaCheckLogin;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.fasterxml.jackson.core.JsonProcessingException;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.domain.R;
import org.flowengine.admin.application.community.dto.AnswerQueryDTO;
import org.flowengine.admin.application.community.dto.AnswerSubmitDTO;
import org.flowengine.admin.application.community.service.IQuestionnaireAnswerService;
import org.flowengine.admin.application.community.vo.AnswerVO;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

/**
 * 问卷回答控制器
 *
 * @author 陈伟华
 */
@Slf4j
@Validated
@RestController("feQuestionnaireAnswerController")
@RequiredArgsConstructor
@RequestMapping("/fe/community/questionnaire-answer")
@Tag(name = "问卷回答管理", description = "问卷回答管理相关接口")
public class QuestionnaireAnswerController {

    private final IQuestionnaireAnswerService answerService;

    @Operation(summary = "提交问卷回答")
    @PostMapping("/{id}/answer")
    public R<Long> submitAnswer(
            @PathVariable("id") Long questionnaireId,
            @Valid @RequestBody AnswerSubmitDTO dto,
            HttpServletRequest request) {
        // 获取IP地址
        if (dto.getIpAddress() == null || dto.getIpAddress().isEmpty()) {
            dto.setIpAddress(getIpAddress(request));
        }
        return R.ok(answerService.submitAnswer(questionnaireId, dto));
    }

    @Operation(summary = "获取回答列表")
    @SaCheckLogin
    @GetMapping("/{id}/answers")
    public R<IPage<AnswerVO>> getAnswerList(
            @PathVariable("id") Long questionnaireId,
            @Valid AnswerQueryDTO dto) {
        dto.setQuestionnaireId(questionnaireId);
        return R.ok(answerService.getAnswerList(dto));
    }

    @Operation(summary = "回答详情")
    @SaCheckLogin
    @GetMapping("/answer/{answerId}")
    public R<AnswerVO> getAnswerDetail(@PathVariable("answerId") Long answerId) throws JsonProcessingException {
        return R.ok(answerService.getAnswerDetail(answerId));
    }

    @Operation(summary = "我的回答")
    @SaCheckLogin
    @GetMapping("/answer/my")
    public R<IPage<AnswerVO>> getMyAnswers(@Valid AnswerQueryDTO dto) {
        return R.ok(answerService.getMyAnswers(dto));
    }

    @Operation(summary = "删除回答")
    @SaCheckLogin
    @DeleteMapping("/answer/{answerId}")
    public R<Boolean> deleteAnswer(@PathVariable("answerId") Long answerId) {
        return R.ok(answerService.deleteAnswer(answerId));
    }

    /**
     * 获取客户端IP地址
     */
    private String getIpAddress(HttpServletRequest request) {
        String ip = request.getHeader("X-Forwarded-For");
        if (ip == null || ip.isEmpty() || "unknown".equalsIgnoreCase(ip)) {
            ip = request.getHeader("Proxy-Client-IP");
        }
        if (ip == null || ip.isEmpty() || "unknown".equalsIgnoreCase(ip)) {
            ip = request.getHeader("WL-Proxy-Client-IP");
        }
        if (ip == null || ip.isEmpty() || "unknown".equalsIgnoreCase(ip)) {
            ip = request.getHeader("HTTP_CLIENT_IP");
        }
        if (ip == null || ip.isEmpty() || "unknown".equalsIgnoreCase(ip)) {
            ip = request.getHeader("HTTP_X_FORWARDED_FOR");
        }
        if (ip == null || ip.isEmpty() || "unknown".equalsIgnoreCase(ip)) {
            ip = request.getRemoteAddr();
        }
        // 多个代理的情况，取第一个IP
        if (ip != null && ip.contains(",")) {
            ip = ip.split(",")[0].trim();
        }
        return ip;
    }
}

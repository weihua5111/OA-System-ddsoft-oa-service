package org.flowengine.oaproject.controller.meeting;

import cn.dev33.satoken.stp.StpUtil;
import com.baomidou.mybatisplus.core.metadata.IPage;
import io.github.resilience4j.ratelimiter.annotation.RateLimiter;
import jakarta.validation.Valid;
import org.flowengine.common.core.domain.R;
import org.flowengine.oaproject.meeting.application.dto.MeetingCreateDTO;
import org.flowengine.oaproject.meeting.application.dto.MeetingQueryDTO;
import org.flowengine.oaproject.meeting.application.dto.MeetingUpdateDTO;
import org.flowengine.oaproject.meeting.application.service.MeetingAppService;
import org.flowengine.oaproject.meeting.application.vo.MeetingVO;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

/**
 * 会议管理 Controller（树节点）
 *
 * @author 陈伟华
 * @since JDK 25
 */
@RestController("oaprojectMeetingController")
@RequestMapping("/oa/meeting")
@Validated
public class MeetingController {

    private static final Logger log = LoggerFactory.getLogger(MeetingController.class);

    private final MeetingAppService meetingAppService;

    public MeetingController(MeetingAppService meetingAppService) {
        this.meetingAppService = meetingAppService;
    }

    // ==================== 会议基础CRUD ====================

    /**
     * 分页查询会议列表
     */
    @GetMapping("/page")
    @RateLimiter(name = "meeting")
    public R<?> getMeetingPage(@Valid MeetingQueryDTO query) {
        long start = System.currentTimeMillis();
        IPage<MeetingVO> page = meetingAppService.queryMeetingPage(query);
        log.info("[Performance] MeetingPage query, page={}, cost={}ms", query.getPageNo(), System.currentTimeMillis() - start);
        return R.ok(page);
    }

    /**
     * 查询会议详情
     */
    @GetMapping("/detail/{id}")
    @RateLimiter(name = "meeting")
    public R<?> getMeetingDetail(@PathVariable Long id) {
        MeetingVO vo = meetingAppService.getMeetingDetail(id);
        return R.ok(vo);
    }

    /**
     * 创建会议
     */
    @PostMapping("/create")
    @RateLimiter(name = "meeting")
    public R<?> createMeeting(@RequestBody @Valid MeetingCreateDTO dto) {
        long start = System.currentTimeMillis();
        Long userId = getCurrentUserId();
        String userName = getCurrentUserUserName();
        Long id = meetingAppService.createMeeting(dto, userId, userName);
        log.info("[Performance] Meeting created, id={}, cost={}ms", id, System.currentTimeMillis() - start);
        return R.ok(id);
    }

    /**
     * 更新会议
     */
    @PutMapping("/update")
    @RateLimiter(name = "meeting")
    public R<?> updateMeeting(@RequestBody @Valid MeetingUpdateDTO dto) {
        long start = System.currentTimeMillis();
        Long userId = getCurrentUserId();
        String userName = getCurrentUserUserName();
        meetingAppService.updateMeeting(dto, userId, userName);
        log.info("[Performance] Meeting updated, id={}, cost={}ms", dto.getId(), System.currentTimeMillis() - start);
        return R.ok();
    }

    /**
     * 删除会议
     */
    @DeleteMapping("/delete/{id}")
    @RateLimiter(name = "meeting")
    public R<?> deleteMeeting(@PathVariable Long id) {
        meetingAppService.deleteMeeting(id, getCurrentUserId(), getCurrentUserUserName());
        return R.ok();
    }

    // ==================== 会议状态操作 ====================

    /**
     * 开始会议
     */
    @PutMapping("/start/{id}")
    @RateLimiter(name = "meeting")
    public R<?> startMeeting(@PathVariable Long id) {
        meetingAppService.startMeeting(id, getCurrentUserId());
        return R.ok();
    }

    /**
     * 结束会议
     */
    @PutMapping("/finish/{id}")
    @RateLimiter(name = "meeting")
    public R<?> finishMeeting(@PathVariable Long id) {
        meetingAppService.finishMeeting(id, getCurrentUserId());
        return R.ok();
    }

    /**
     * 取消会议
     */
    @PutMapping("/cancel/{id}")
    @RateLimiter(name = "meeting")
    public R<?> cancelMeeting(@PathVariable Long id, @RequestParam String reason) {
        meetingAppService.cancelMeeting(id, getCurrentUserId(), reason);
        return R.ok();
    }

    // ==================== 内部工具方法 ====================

    private Long getCurrentUserId() {
        try {
            Object loginId = StpUtil.getLoginId();
            if (loginId instanceof Long) {
                return (Long) loginId;
            } else if (loginId instanceof String) {
                return Long.parseLong((String) loginId);
            }
            return Long.parseLong(loginId.toString());
        } catch (Exception e) {
            log.warn("Failed to get current user id", e);
            return 1L;
        }
    }

    private String getCurrentUserUserName() {
        try {
            return StpUtil.getLoginIdAsString();
        } catch (Exception e) {
            log.warn("Failed to get current user name", e);
            return "系统用户";
        }
    }
}
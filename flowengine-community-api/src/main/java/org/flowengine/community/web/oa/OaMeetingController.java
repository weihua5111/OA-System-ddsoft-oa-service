/*
 * Decompiled with CFR 0.152.
 * 
 * Could not load the following classes:
 *  com.baomidou.mybatisplus.core.metadata.IPage
 *  io.github.resilience4j.ratelimiter.annotation.RateLimiter
 *  jakarta.servlet.http.HttpServletResponse
 *  lombok.Generated
 *  org.flowengine.common.core.domain.R
 *  org.flowengine.common.security.SecurityContext
 *  org.flowengine.community.domain.service.oa.OaMeetingService
 *  org.slf4j.Logger
 *  org.slf4j.LoggerFactory
 *  org.springframework.web.bind.annotation.DeleteMapping
 *  org.springframework.web.bind.annotation.GetMapping
 *  org.springframework.web.bind.annotation.PathVariable
 *  org.springframework.web.bind.annotation.PostMapping
 *  org.springframework.web.bind.annotation.PutMapping
 *  org.springframework.web.bind.annotation.RequestBody
 *  org.springframework.web.bind.annotation.RequestMapping
 *  org.springframework.web.bind.annotation.RequestParam
 *  org.springframework.web.bind.annotation.RestController
 *  org.springframework.web.multipart.MultipartFile
 */
package org.flowengine.community.web.oa;

import com.baomidou.mybatisplus.core.metadata.IPage;
import io.github.resilience4j.ratelimiter.annotation.RateLimiter;
import jakarta.servlet.http.HttpServletResponse;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import cn.dev33.satoken.exception.NotLoginException;
import cn.dev33.satoken.stp.StpUtil;
import lombok.Generated;
import org.flowengine.common.core.domain.R;
import org.flowengine.common.security.SecurityContext;
import org.flowengine.community.domain.service.oa.OaMeetingService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;
import cn.dev33.satoken.annotation.SaCheckPermission;

@RestController(value="flowengineCommunityOaMeetingController")
@RequestMapping(value={"/fe/oa-c/meeting"})
public class OaMeetingController {
    private static final Logger log = LoggerFactory.getLogger(OaMeetingController.class);
    private final OaMeetingService meetingService;

    @SaCheckPermission(value = {"oa:meeting:list"})
    @GetMapping(value={"/list"})
    @RateLimiter(name="rate:oa:meeting")
    public R<?> list(@RequestParam(required=false) String keyword, @RequestParam(required=false) String status, @RequestParam(required=false) String roomId, @RequestParam(required=false) String beginBeginDate, @RequestParam(required=false) String endBeginDate, @RequestParam(required=false, defaultValue="1") int pageNo, @RequestParam(required=false, defaultValue="20") int pageSize) {
        long start = System.currentTimeMillis();
        IPage page = this.meetingService.findMeetingPage(keyword, status, roomId, beginBeginDate, endBeginDate, pageNo, pageSize);
        log.info("[Performance] MeetingList API, keyword={}, status={}, cost={}ms", new Object[]{keyword, status, System.currentTimeMillis() - start});
        return R.ok((Object)page);
    }

    @SaCheckPermission(value = {"oa:meeting:query"})
    @GetMapping(value={"/detail/{id}"})
    @RateLimiter(name="rate:oa:meeting")
    public R<?> detail(@PathVariable String id) {
        long start = System.currentTimeMillis();
        Object detail = this.meetingService.findMeetingDetail(id);
        log.info("[Performance] MeetingDetail API, id={}, cost={}ms", (Object)id, (Object)(System.currentTimeMillis() - start));
        return R.ok((Object)detail);
    }

    @SaCheckPermission(value = {"oa:meeting:query"})
    @GetMapping(value={"/count"})
    @RateLimiter(name="rate:oa:meeting")
    public R<?> count(@RequestParam(required=false) String status) {
        return R.ok((Object)this.meetingService.findMeetingCount(status));
    }

    @SaCheckPermission(value = {"oa:meeting:add"})
    @PostMapping(value={"/create"})
    @RateLimiter(name="rate:oa:meeting")
    public R<?> create(@RequestBody Map<String, Object> data) {
        long start = System.currentTimeMillis();
        String id = this.meetingService.createMeeting(data, this.getCurrentUserId());
        log.info("[Performance] MeetingCreate API, id={}, cost={}ms", (Object)id, (Object)(System.currentTimeMillis() - start));
        return R.ok((Object)id);
    }

    @SaCheckPermission(value = {"oa:meeting:edit"})
    @PutMapping(value={"/update/{id}"})
    @RateLimiter(name="rate:oa:meeting")
    public R<?> update(@PathVariable String id, @RequestBody Map<String, Object> data) {
        long start = System.currentTimeMillis();
        this.meetingService.updateMeeting(id, data, this.getCurrentUserId());
        log.info("[Performance] MeetingUpdate API, id={}, cost={}ms", (Object)id, (Object)(System.currentTimeMillis() - start));
        return R.ok();
    }

    @SaCheckPermission(value = {"oa:meeting:cancel"})
    @PostMapping(value={"/cancel/{id}"})
    @RateLimiter(name="rate:oa:meeting")
    public R<?> cancel(@PathVariable String id) {
        long start = System.currentTimeMillis();
        this.meetingService.cancelMeeting(id, this.getCurrentUserId());
        log.info("[Performance] MeetingCancel API, id={}, cost={}ms", (Object)id, (Object)(System.currentTimeMillis() - start));
        return R.ok();
    }

    @SaCheckPermission(value = {"oa:meeting:remove"})
    @DeleteMapping(value={"/delete/{id}"})
    @RateLimiter(name="rate:oa:meeting")
    public R<?> delete(@PathVariable String id) {
        long start = System.currentTimeMillis();
        this.meetingService.deleteMeeting(id, this.getCurrentUserId());
        log.info("[Performance] MeetingDelete API, id={}, cost={}ms", (Object)id, (Object)(System.currentTimeMillis() - start));
        return R.ok();
    }

    @SaCheckPermission(value = {"oa:meeting:remove"})
    @PostMapping(value={"/delete/logic/{id}"})
    @RateLimiter(name="rate:oa:meeting")
    public R<?> deleteLogic(@PathVariable String id) {
        long start = System.currentTimeMillis();
        this.meetingService.deleteMeeting(id, this.getCurrentUserId());
        log.info("[Performance] MeetingDeleteLogic API, id={}, cost={}ms", (Object)id, (Object)(System.currentTimeMillis() - start));
        return R.ok();
    }

    @SaCheckPermission(value = {"oa:meeting:signin"})
    @PostMapping(value={"/signin/{id}"})
    @RateLimiter(name="rate:oa:meeting")
    public R<?> signin(@PathVariable String id) {
        long start = System.currentTimeMillis();
        this.meetingService.meetingSignin(id, this.getCurrentUserId());
        log.info("[Performance] MeetingSignin API, id={}, cost={}ms", (Object)id, (Object)(System.currentTimeMillis() - start));
        return R.ok();
    }

    @SaCheckPermission(value = {"oa:meeting:signinWechat"})
    @GetMapping(value={"/signin/wechat"})
    @RateLimiter(name="rate:oa:meeting")
    public R<?> wechatSignin(@RequestParam String meetingId, @RequestParam(required=false) String code) {
        long start = System.currentTimeMillis();
        this.meetingService.meetingSignin(meetingId, this.getCurrentUserId());
        log.info("[Performance] MeetingWechatSignin API, meetingId={}, cost={}ms", (Object)meetingId, (Object)(System.currentTimeMillis() - start));
        return R.ok();
    }

    @SaCheckPermission(value = {"oa:meeting:signup"})
    @PostMapping(value={"/signup/single"})
    @RateLimiter(name="rate:oa:meeting")
    public R<?> signupSingle(@RequestBody Map<String, Object> data) {
        long start = System.currentTimeMillis();
        this.meetingService.signupSingle(data, this.getCurrentUserId());
        log.info("[Performance] MeetingSignupSingle API, meetingId={}, cost={}ms", data.get("meetingId"), (Object)(System.currentTimeMillis() - start));
        return R.ok();
    }

    @SaCheckPermission(value = {"oa:meeting:signup"})
    @PostMapping(value={"/signup/dept"})
    @RateLimiter(name="rate:oa:meeting")
    public R<?> signupDept(@RequestBody Map<String, Object> data) {
        long start = System.currentTimeMillis();
        this.meetingService.signupDept(data, this.getCurrentUserId());
        log.info("[Performance] MeetingSignupDept API, meetingId={}, cost={}ms", data.get("meetingId"), (Object)(System.currentTimeMillis() - start));
        return R.ok();
    }

    @SaCheckPermission(value = {"oa:meeting:roomList"})
    @GetMapping(value={"/room/list"})
    @RateLimiter(name="rate:oa:meeting")
    public R<?> roomList(@RequestParam(required=false) String name, @RequestParam(required=false) String device, @RequestParam(required=false) Integer capacity, @RequestParam(required=false) String companyId) {
        long start = System.currentTimeMillis();
        List list = this.meetingService.findMeetingRoomList(name, device, capacity, companyId);
        log.info("[Performance] MeetingRoomList API, cost={}ms", (Object)(System.currentTimeMillis() - start));
        return R.ok((Object)list);
    }

    @SaCheckPermission(value = {"oa:meeting:roomQuery"})
    @GetMapping(value={"/room/detail/{id}"})
    @RateLimiter(name="rate:oa:meeting")
    public R<?> roomDetail(@PathVariable String id) {
        return R.ok((Object)this.meetingService.findMeetingRoomDetail(id));
    }

    @SaCheckPermission(value = {"oa:meeting:roomAdd"})
    @PostMapping(value={"/room/create"})
    @RateLimiter(name="rate:oa:meeting")
    public R<?> roomCreate(@RequestBody Map<String, Object> data) {
        long start = System.currentTimeMillis();
        String id = this.meetingService.createMeetingRoom(data, this.getCurrentUserId());
        log.info("[Performance] MeetingRoomCreate API, id={}, cost={}ms", (Object)id, (Object)(System.currentTimeMillis() - start));
        return R.ok((Object)id);
    }

    @SaCheckPermission(value = {"oa:meeting:roomEdit"})
    @PutMapping(value={"/room/update/{id}"})
    @RateLimiter(name="rate:oa:meeting")
    public R<?> roomUpdate(@PathVariable String id, @RequestBody Map<String, Object> data) {
        long start = System.currentTimeMillis();
        this.meetingService.updateMeetingRoom(id, data, this.getCurrentUserId());
        log.info("[Performance] MeetingRoomUpdate API, id={}, cost={}ms", (Object)id, (Object)(System.currentTimeMillis() - start));
        return R.ok();
    }

    @SaCheckPermission(value = {"oa:meeting:roomRemove"})
    @DeleteMapping(value={"/room/delete/{id}"})
    @RateLimiter(name="rate:oa:meeting")
    public R<?> roomDelete(@PathVariable String id) {
        long start = System.currentTimeMillis();
        this.meetingService.deleteMeetingRoom(id, this.getCurrentUserId());
        log.info("[Performance] MeetingRoomDelete API, id={}, cost={}ms", (Object)id, (Object)(System.currentTimeMillis() - start));
        return R.ok();
    }

    @SaCheckPermission(value = {"oa:meeting:roomQuery"})
    @GetMapping(value={"/room/usage/{roomId}"})
    @RateLimiter(name="rate:oa:meeting")
    public R<?> roomUsage(@PathVariable String roomId) {
        return R.ok((Object)this.meetingService.findMeetingRoomUsage(roomId));
    }

    @SaCheckPermission(value = {"oa:meeting:query"})
    @GetMapping(value={"/room/type/dict"})
    @RateLimiter(name="rate:oa:meeting")
    public R<?> roomTypeDict() {
        return R.ok((Object)this.meetingService.getMeetingRoomTypeDict());
    }

    @SaCheckPermission(value = {"oa:meeting:roomFree"})
    @PostMapping(value={"/room/free"})
    @RateLimiter(name="rate:oa:meeting")
    public R<?> roomFree(@RequestBody Map<String, Object> data) {
        long start = System.currentTimeMillis();
        log.info("[Performance] MeetingRoomFree API, cost={}ms", (Object)(System.currentTimeMillis() - start));
        return R.ok(Collections.emptyList());
    }

    @SaCheckPermission(value = {"oa:meeting:personList"})
    @GetMapping(value={"/person/list/{meetingId}"})
    @RateLimiter(name="rate:oa:meeting")
    public R<?> personList(@PathVariable String meetingId) {
        return R.ok((Object)this.meetingService.findMeetingPersonList(meetingId));
    }

    @SaCheckPermission(value = {"oa:meeting:deptList"})
    @GetMapping(value={"/dept/list/{meetingId}"})
    @RateLimiter(name="rate:oa:meeting")
    public R<?> deptList(@PathVariable String meetingId) {
        return R.ok((Object)this.meetingService.findMeetingDeptList(meetingId));
    }

    @SaCheckPermission(value = {"oa:meeting:personList"})
    @GetMapping(value={"/dept/person/list/{meetingId}"})
    @RateLimiter(name="rate:oa:meeting")
    public R<?> deptPersonList(@PathVariable String meetingId) {
        return R.ok((Object)this.meetingService.findMeetingDeptPersonList(meetingId));
    }

    @SaCheckPermission(value = {"oa:meeting:agendaList"})
    @GetMapping(value={"/agenda/list/{meetingId}"})
    @RateLimiter(name="rate:oa:meeting")
    public R<?> agendaList(@PathVariable String meetingId) {
        return R.ok((Object)this.meetingService.findMeetingAgendaList(meetingId));
    }

    @SaCheckPermission(value = {"oa:meeting:agendaAdd"})
    @PostMapping(value={"/agenda/add"})
    @RateLimiter(name="rate:oa:meeting")
    public R<?> agendaAdd(@RequestBody Map<String, Object> data) {
        long start = System.currentTimeMillis();
        log.info("[Performance] MeetingAgendaAdd API, meetingId={}, cost={}ms", data.get("meetingId"), (Object)(System.currentTimeMillis() - start));
        return R.ok();
    }

    @SaCheckPermission(value = {"oa:meeting:agendaEdit"})
    @PutMapping(value={"/agenda/update"})
    @RateLimiter(name="rate:oa:meeting")
    public R<?> agendaUpdate(@RequestBody Map<String, Object> data) {
        long start = System.currentTimeMillis();
        log.info("[Performance] MeetingAgendaUpdate API, id={}, cost={}ms", data.get("id"), (Object)(System.currentTimeMillis() - start));
        return R.ok();
    }

    @SaCheckPermission(value = {"oa:meeting:agendaRemove"})
    @DeleteMapping(value={"/agenda/delete/{id}"})
    @RateLimiter(name="rate:oa:meeting")
    public R<?> agendaDelete(@PathVariable String id) {
        long start = System.currentTimeMillis();
        log.info("[Performance] MeetingAgendaDelete API, id={}, cost={}ms", (Object)id, (Object)(System.currentTimeMillis() - start));
        return R.ok();
    }

    @SaCheckPermission(value = {"oa:meeting:minutesQuery"})
    @GetMapping(value={"/minutes/{meetingId}"})
    @RateLimiter(name="rate:oa:meeting")
    public R<?> minutes(@PathVariable String meetingId) {
        return R.ok((Object)this.meetingService.findMeetingAgendaList(meetingId));
    }

    @SaCheckPermission(value = {"oa:meeting:minutesAdd"})
    @PostMapping(value={"/minutes/create"})
    @RateLimiter(name="rate:oa:meeting")
    public R<?> minutesCreate(@RequestBody Map<String, Object> data) {
        long start = System.currentTimeMillis();
        log.info("[Performance] MeetingMinutesCreate API, meetingId={}, cost={}ms", data.get("meetingId"), (Object)(System.currentTimeMillis() - start));
        return R.ok();
    }

    @SaCheckPermission(value = {"oa:meeting:vote"})
    @GetMapping(value={"/vote/{id}"})
    @RateLimiter(name="rate:oa:meeting")
    public R<?> voteDetail(@PathVariable String id) {
        return R.ok();
    }

    @SaCheckPermission(value = {"oa:meeting:voteAdd"})
    @PostMapping(value={"/vote/add"})
    @RateLimiter(name="rate:oa:meeting")
    public R<?> voteAdd(@RequestBody Map<String, Object> data) {
        long start = System.currentTimeMillis();
        log.info("[Performance] MeetingVoteAdd API, agendaId={}, cost={}ms", data.get("agendaId"), (Object)(System.currentTimeMillis() - start));
        return R.ok();
    }

    @SaCheckPermission(value = {"oa:meeting:voteRemove"})
    @DeleteMapping(value={"/vote/delete/{id}"})
    @RateLimiter(name="rate:oa:meeting")
    public R<?> voteDelete(@PathVariable String id) {
        long start = System.currentTimeMillis();
        log.info("[Performance] MeetingVoteDelete API, id={}, cost={}ms", (Object)id, (Object)(System.currentTimeMillis() - start));
        return R.ok();
    }

    @SaCheckPermission(value = {"oa:meeting:vote"})
    @PostMapping(value={"/vote/user"})
    @RateLimiter(name="rate:oa:meeting")
    public R<?> voteUser(@RequestBody Map<String, Object> data) {
        long start = System.currentTimeMillis();
        log.info("[Performance] MeetingUserVote API, voteId={}, cost={}ms", data.get("voteId"), (Object)(System.currentTimeMillis() - start));
        return R.ok();
    }

    @SaCheckPermission(value = {"oa:meeting:matterList"})
    @GetMapping(value={"/matter/list/{agendaId}"})
    @RateLimiter(name="rate:oa:meeting")
    public R<?> matterList(@PathVariable String agendaId) {
        return R.ok(Collections.emptyList());
    }

    @SaCheckPermission(value = {"oa:meeting:matterAdd"})
    @PostMapping(value={"/matter/add"})
    @RateLimiter(name="rate:oa:meeting")
    public R<?> matterAdd(@RequestBody Map<String, Object> data) {
        long start = System.currentTimeMillis();
        log.info("[Performance] MeetingMatterAdd API, agendaId={}, cost={}ms", data.get("agendaId"), (Object)(System.currentTimeMillis() - start));
        return R.ok();
    }

    @SaCheckPermission(value = {"oa:meeting:matterEdit"})
    @PutMapping(value={"/matter/update"})
    @RateLimiter(name="rate:oa:meeting")
    public R<?> matterUpdate(@RequestBody Map<String, Object> data) {
        long start = System.currentTimeMillis();
        log.info("[Performance] MeetingMatterUpdate API, id={}, cost={}ms", data.get("id"), (Object)(System.currentTimeMillis() - start));
        return R.ok();
    }

    @SaCheckPermission(value = {"oa:meeting:matterRemove"})
    @DeleteMapping(value={"/matter/delete/{id}"})
    @RateLimiter(name="rate:oa:meeting")
    public R<?> matterDelete(@PathVariable String id) {
        long start = System.currentTimeMillis();
        log.info("[Performance] MeetingMatterDelete API, id={}, cost={}ms", (Object)id, (Object)(System.currentTimeMillis() - start));
        return R.ok();
    }

    @SaCheckPermission(value = {"oa:meeting:logQuery"})
    @GetMapping(value={"/log/{tableId}"})
    @RateLimiter(name="rate:oa:meeting")
    public R<?> meetingLog(@PathVariable String tableId) {
        return R.ok((Object)this.meetingService.findMeetingLog(tableId));
    }

    @SaCheckPermission(value = {"oa:meeting:qrcode"})
    @GetMapping(value={"/qrcode/{meetingId}"})
    @RateLimiter(name="rate:oa:meeting")
    public R<?> createQRCode(@PathVariable String meetingId) {
        long start = System.currentTimeMillis();
        log.info("[Performance] MeetingQRCode API, meetingId={}, cost={}ms", (Object)meetingId, (Object)(System.currentTimeMillis() - start));
        return R.ok();
    }

    @SaCheckPermission(value = {"oa:meeting:share"})
    @PostMapping(value={"/share"})
    @RateLimiter(name="rate:oa:meeting")
    public R<?> share(@RequestBody Map<String, Object> data) {
        long start = System.currentTimeMillis();
        this.meetingService.shareMeeting(data, this.getCurrentUserId());
        log.info("[Performance] MeetingShare API, meetingId={}, cost={}ms", data.get("meetingId"), (Object)(System.currentTimeMillis() - start));
        return R.ok();
    }

    @SaCheckPermission(value = {"oa:meeting:callDept"})
    @PostMapping(value={"/call/dept"})
    @RateLimiter(name="rate:oa:meeting")
    public R<?> callDept(@RequestBody Map<String, Object> data) {
        long start = System.currentTimeMillis();
        this.meetingService.callDept(data, this.getCurrentUserId());
        log.info("[Performance] MeetingCallDept API, meetingId={}, cost={}ms", data.get("meetingId"), (Object)(System.currentTimeMillis() - start));
        return R.ok();
    }

    @SaCheckPermission(value = {"oa:meeting:callDept"})
    @PostMapping(value={"/call/dept/all"})
    @RateLimiter(name="rate:oa:meeting")
    public R<?> callDeptAll(@RequestBody Map<String, Object> data) {
        long start = System.currentTimeMillis();
        this.meetingService.callDept(data, this.getCurrentUserId());
        log.info("[Performance] MeetingCallDeptAll API, meetingId={}, cost={}ms", data.get("meetingId"), (Object)(System.currentTimeMillis() - start));
        return R.ok();
    }

    @SaCheckPermission(value = {"oa:meeting:callUser"})
    @PostMapping(value={"/call/user"})
    @RateLimiter(name="rate:oa:meeting")
    public R<?> callUser(@RequestBody Map<String, Object> data) {
        long start = System.currentTimeMillis();
        this.meetingService.callUser(data, this.getCurrentUserId());
        log.info("[Performance] MeetingCallUser API, meetingId={}, cost={}ms", data.get("meetingId"), (Object)(System.currentTimeMillis() - start));
        return R.ok();
    }

    @SaCheckPermission(value = {"oa:meeting:callUser"})
    @PostMapping(value={"/call/user/all"})
    @RateLimiter(name="rate:oa:meeting")
    public R<?> callUserAll(@RequestBody Map<String, Object> data) {
        long start = System.currentTimeMillis();
        this.meetingService.callUser(data, this.getCurrentUserId());
        log.info("[Performance] MeetingCallUserAll API, meetingId={}, cost={}ms", data.get("meetingId"), (Object)(System.currentTimeMillis() - start));
        return R.ok();
    }

    @SaCheckPermission(value = {"oa:meeting:query"})
    @GetMapping(value={"/type/dict"})
    @RateLimiter(name="rate:oa:meeting")
    public R<?> typeDict() {
        return R.ok((Object)this.meetingService.getMeetingTypeDict());
    }

    @SaCheckPermission(value = {"oa:meeting:query"})
    @GetMapping(value={"/upcoming-minutes/get"})
    @RateLimiter(name="rate:oa:meeting")
    public R<?> getUpcomingMinutes() {
        return R.ok();
    }

    @SaCheckPermission(value = {"oa:meeting:edit"})
    @PostMapping(value={"/upcoming-minutes/save"})
    @RateLimiter(name="rate:oa:meeting")
    public R<?> saveUpcomingMinutes(@RequestBody Map<String, Object> data) {
        long start = System.currentTimeMillis();
        log.info("[Performance] MeetingUpcomingMinutesSave API, cost={}ms", (Object)(System.currentTimeMillis() - start));
        return R.ok();
    }

    @SaCheckPermission(value = {"oa:meeting:export"})
    @PostMapping(value={"/export"})
    @RateLimiter(name="rate:oa:meeting")
    public void exportMeeting(HttpServletResponse response) {
        long start = System.currentTimeMillis();
        log.info("[Performance] MeetingExport API, cost={}ms", (Object)(System.currentTimeMillis() - start));
    }

    @SaCheckPermission(value = {"oa:meeting:exportPerson"})
    @PostMapping(value={"/export/person"})
    @RateLimiter(name="rate:oa:meeting")
    public void exportMeetingPerson(HttpServletResponse response, @RequestBody Map<String, Object> data) {
        long start = System.currentTimeMillis();
        log.info("[Performance] MeetingPersonExport API, cost={}ms", (Object)(System.currentTimeMillis() - start));
    }

    @SaCheckPermission(value = {"oa:meeting:exportDept"})
    @PostMapping(value={"/export/dept"})
    @RateLimiter(name="rate:oa:meeting")
    public void exportMeetingDept(HttpServletResponse response, @RequestBody Map<String, Object> data) {
        long start = System.currentTimeMillis();
        log.info("[Performance] MeetingDeptExport API, cost={}ms", (Object)(System.currentTimeMillis() - start));
    }

    @SaCheckPermission(value = {"oa:meeting:import"})
    @GetMapping(value={"/import/template"})
    @RateLimiter(name="rate:oa:meeting")
    public void importTemplate(HttpServletResponse response) {
    }

    @SaCheckPermission(value = {"oa:meeting:import"})
    @PostMapping(value={"/import"}, consumes={"multipart/form-data"})
    @RateLimiter(name="rate:oa:meeting")
    public R<?> importMeeting(MultipartFile file, HttpServletResponse response) {
        long start = System.currentTimeMillis();
        log.info("[Performance] MeetingImport API, cost={}ms", (Object)(System.currentTimeMillis() - start));
        return R.ok();
    }

    private String getCurrentUserId() {
        // 20261016-chenweihua-安全加固：原实现取不到登录人时兜底为 "1"（租户管理员），
        // 叠加 /fe/oa-c/** 的匿名放行，匿名请求能以管理员身份导入会议数据，且留痕全部记成 1 号用户。
        // 改为取真实登录人，取不到即抛 NotLoginException（401）：
        // 「取不到登录人」不等于「用管理员继续」。
        Long userId = SecurityContext.getCurrentUserIdOrNull();
        if (userId == null) {
            throw NotLoginException.newInstance(StpUtil.getLoginType(),
                "not-login", "未登录或登录状态已失效", null);
        }
        return userId.toString();
    }

    @Generated
    public OaMeetingController(OaMeetingService meetingService) {
        this.meetingService = meetingService;
    }
}

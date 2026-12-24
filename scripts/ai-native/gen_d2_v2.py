"""D2 真双轨返工生成器（v2）。

Enterprise dual-track: system 层只做权限/租户/幂等/安全闸门 + AI 侧投影审计，
业务状态一律经 D2BusinessDelegate 委派到既有确定性领域服务。
"""
from __future__ import annotations
import json
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]
SYS = ROOT / "flowengine-modules/flowengine-system/src/main/java/org/flowengine/system"
TEST = ROOT / "flowengine-modules/flowengine-system/src/test/java/org/flowengine/system/service/impl"


def w(rel: Path | str, text: str):
    p = ROOT / rel if isinstance(rel, str) else rel
    p.parent.mkdir(parents=True, exist_ok=True)
    p.write_text(text.rstrip() + "\n", encoding="utf-8", newline="\n")


def wj(rel: str, obj):
    w(rel, json.dumps(obj, ensure_ascii=False, indent=2))


# 每任务：真实既有权限码 + 委派动作码 + 核心安全防线
TASKS = [
    dict(id="D2-01-01", cap="Workbench", obj="WorkbenchLayout",
         plist="portal:layout:query", psave="portal:layout:edit",
         action="workbench.layout.save", event="WorkbenchLayoutSaved",
         guard='if (!support.isValidJson(cardsJson)) throw new ServiceException("[D2_WORKBENCH_CARDS_INVALID] 卡片配置不是合法 JSON");',
         guard_tokens=["D2_WORKBENCH_CARDS_INVALID"],
         args='args.put("viewMode", viewMode); args.put("cardsJson", cardsJson); args.put("isDefault", "1");',
         biz_ref="viewMode"),
    dict(id="D2-02-01", cap="CollabTaskLifecycle", obj="D2CollabTaskLifecycle",
         plist="task:task:edit", psave="task:task:add",
         action="collab.task.create", event="D2CollabTaskTransitioned",
         guard='support.requireNonBlank(title, "D2_TASK_TITLE_REQUIRED", "任务标题不能为空");',
         guard_tokens=["D2_TASK_TITLE_REQUIRED"],
         args='args.put("title", title); args.put("description", description);',
         biz_ref="title"),
    dict(id="D2-03-01", cap="PersonalSpace", obj="D2PersonalItem",
         plist="portal:layout:query", psave="portal:layout:query",
         action="personal.items.summary", event="D2PersonalSummaryGenerated",
         guard='// 个人事项仅限当前登录人，委派服务从登录态取 actorId，不接受外部传入用户 ID',
         guard_tokens=["D2PersonalSummaryGenerated"],
         args='',
         biz_ref='"SELF"'),
    dict(id="D2-04-01", cap="Schedule", obj="D2Schedule",
         plist="task:schedule:edit", psave="crm:schedule:add",
         action="schedule.create", event="D2ScheduleCreated",
         guard='support.requireNonBlank(title, "D2_SCHEDULE_TITLE_REQUIRED", "日程标题不能为空");\n        if (endAt != null && startAt != null && endAt.compareTo(startAt) <= 0) throw new ServiceException("[D2_SCHEDULE_RANGE_INVALID] 结束时间必须晚于开始时间");',
         guard_tokens=["D2_SCHEDULE_TITLE_REQUIRED", "D2_SCHEDULE_RANGE_INVALID"],
         args='args.put("title", title); args.put("startAt", startAt); args.put("endAt", endAt);',
         biz_ref="title"),
    dict(id="D2-05-01", cap="Meeting", obj="D2Meeting",
         plist="portal:layout:query", psave="portal:panel:edit",
         action="meeting.archive", event="D2MeetingArchived",
         guard='if (meetingId == null) throw new ServiceException("[D2_MEETING_ID_REQUIRED] 会议ID不能为空");',
         guard_tokens=["D2_MEETING_ID_REQUIRED"],
         args='args.put("meetingId", meetingId); args.put("minutes", minutes);',
         biz_ref="String.valueOf(meetingId)"),
    dict(id="D2-05-02", cap="RoomBooking", obj="D2RoomBooking",
         plist="reservation:workbench:view", psave="reservation:order:reschedule",
         action="room.booking.create", event="D2RoomBooked",
         guard='support.requireNonBlank(roomId, "D2_ROOM_REQUIRED", "会议室不能为空");\n        if (endAt != null && startAt != null && endAt.compareTo(startAt) <= 0) throw new ServiceException("[D2_ROOM_RANGE_INVALID] 结束时间必须晚于开始时间");',
         guard_tokens=["D2_ROOM_REQUIRED", "D2_ROOM_RANGE_INVALID"],
         args='args.put("roomId", roomId); args.put("date", date); args.put("start", startAt); args.put("end", endAt); args.put("requestKey", requestKey);',
         biz_ref="roomId"),
    dict(id="D2-06-01", cap="Im", obj="D2ImMessage",
         plist="portal:layout:query", psave="portal:layout:query",
         action="im.draft", event="D2ImReplyDrafted",
         guard='if (content != null && UNSAFE.matcher(content).find()) throw new ServiceException("[D2_IM_SENSITIVE_BLOCKED] 内容包含敏感或脚本注入");',
         guard_tokens=["D2_IM_SENSITIVE_BLOCKED", "UNSAFE"],
         args='args.put("sessionId", sessionId); args.put("content", content);',
         biz_ref="sessionId",
         extra_import="import java.util.regex.Pattern;\n",
         extra_field='    private static final Pattern UNSAFE = Pattern.compile("(?is)<\\\\s*script\\\\b|javascript\\\\s*:|\\\\bon[a-z]+\\\\s*=");\n'),
    dict(id="D2-07-01", cap="Notice", obj="D2NoticePolicy",
         plist="notice:options:query", psave="notice:options:add",
         action="notice.publish", event="D2NoticePublished",
         guard='support.requireNonBlank(version, "D2_NOTICE_VERSION_REQUIRED", "制度版本不能为空");',
         guard_tokens=["D2_NOTICE_VERSION_REQUIRED"],
         args='args.put("title", title); args.put("content", content); args.put("docCode", version);',
         biz_ref="version"),
    dict(id="D2-08-01", cap="FileAsset", obj="D2FileAsset",
         plist="workbench:file:list", psave="workbench:file:save",
         action="file.share", event="D2FileShared",
         guard='if (fileId == null) throw new ServiceException("[D2_FILE_ID_REQUIRED] 文件ID不能为空");\n        support.requireNonBlank(newName, "D2_FILE_NAME_REQUIRED", "文件名不能为空");',
         guard_tokens=["D2_FILE_ID_REQUIRED", "D2_FILE_NAME_REQUIRED"],
         args='args.put("fileId", fileId); args.put("newName", newName);',
         biz_ref="String.valueOf(fileId)"),
    dict(id="D2-09-01", cap="InfoContent", obj="D2InfoContent",
         plist="community:group:query", psave="community:group:add",
         action="info.ai.draft", event="D2InfoAiDrafted",
         guard='if (content != null && XSS.matcher(content).find()) throw new ServiceException("[D2_INFO_XSS_BLOCKED] 内容包含脚本注入");',
         guard_tokens=["D2_INFO_XSS_BLOCKED", "XSS"],
         args='args.put("title", title); args.put("content", content); args.put("columnCode", columnCode);',
         biz_ref="columnCode",
         extra_import="import java.util.regex.Pattern;\n",
         extra_field='    private static final Pattern XSS = Pattern.compile("(?is)<\\\\s*script\\\\b|javascript\\\\s*:|\\\\bon[a-z]+\\\\s*=");\n'),
    dict(id="D2-10-01", cap="QaCommunity", obj="D2QaPost",
         plist="answer:question:list", psave="answer:question:publish",
         action="qa.ai.answer", event="D2QaAiAnswerDrafted",
         guard='if (content != null && UNSAFE.matcher(content).find()) throw new ServiceException("[D2_QA_CONTENT_UNSAFE] 内容包含不安全片段");',
         guard_tokens=["D2_QA_CONTENT_UNSAFE", "UNSAFE"],
         args='args.put("title", title); args.put("content", content);',
         biz_ref="title",
         extra_import="import java.util.regex.Pattern;\n",
         extra_field='    private static final Pattern UNSAFE = Pattern.compile("(?is)<\\\\s*script\\\\b|javascript\\\\s*:|\\\\bon[a-z]+\\\\s*=");\n'),
    dict(id="D2-10-02", cap="ExamLearning", obj="D2ExamRecord",
         plist="exam:manage:query", psave="exam:take:answer",
         action="exam.submit", event="D2ExamSubmitted",
         guard='if (sessionId == null) throw new ServiceException("[D2_EXAM_SESSION_REQUIRED] 考试会话ID不能为空");',
         guard_tokens=["D2_EXAM_SESSION_REQUIRED"],
         args='args.put("sessionId", sessionId); args.put("forced", false);',
         biz_ref="String.valueOf(sessionId)"),
]

# 各任务核心方法签名（Controller 调用）
SIGNATURES = {
    "Workbench": ("applyAiView", "String viewMode, String cardsJson, String requestKey"),
    "CollabTaskLifecycle": ("createTask", "String title, String description, String requestKey"),
    "PersonalSpace": ("summary", "String requestKey"),
    "Schedule": ("createSchedule", "String title, String startAt, String endAt, String requestKey"),
    "Meeting": ("archiveMeeting", "Long meetingId, String minutes, String requestKey"),
    "RoomBooking": ("bookRoom", "String roomId, String date, String startAt, String endAt, String requestKey"),
    "Im": ("draftReply", "String sessionId, String content, String requestKey"),
    "Notice": ("publishPolicy", "String title, String version, String content, String requestKey"),
    "FileAsset": ("renameFile", "Long fileId, String newName, String requestKey"),
    "InfoContent": ("aiDraft", "String title, String columnCode, String content, String requestKey"),
    "QaCommunity": ("aiAnswer", "String title, String content, String requestKey"),
    "ExamLearning": ("submitExam", "Long sessionId, String requestKey"),
}

# 核心方法入参组装（覆盖默认 args）
ARGS_BUILD = {
    "Workbench": '        args.put("viewMode", viewMode); args.put("cardsJson", cardsJson); args.put("isDefault", "1");',
    "CollabTaskLifecycle": '        args.put("title", title); args.put("description", description);',
    "PersonalSpace": '',
    "Schedule": '        args.put("title", title); args.put("startAt", startAt); args.put("endAt", endAt);',
    "Meeting": '        args.put("meetingId", meetingId); args.put("minutes", minutes);',
    "RoomBooking": '        args.put("roomId", roomId); args.put("date", date); args.put("start", startAt); args.put("end", endAt); args.put("requestKey", requestKey);',
    "Im": '        args.put("sessionId", sessionId); args.put("content", content);',
    "Notice": '        args.put("title", title); args.put("content", content); args.put("docCode", version);',
    "FileAsset": '        args.put("fileId", fileId); args.put("newName", newName);',
    "InfoContent": '        args.put("title", title); args.put("content", content); args.put("columnCode", columnCode);',
    "QaCommunity": '        args.put("title", title); args.put("content", content);',
    "ExamLearning": '        args.put("sessionId", sessionId); args.put("forced", false);',
}


def gen(t):
    cap = t["cap"]; obj = t["obj"]; id_ = t["id"]
    m, sig = SIGNATURES[cap]
    plist, psave = t["plist"], t["psave"]
    action, event = t["action"], t["event"]
    extra_imp = t.get("extra_import", "")
    extra_fld = t.get("extra_field", "")
    # 核心防线放在参数代入前
    core = f"""    @Override
    @Transactional(rollbackFor = Exception.class)
    public Map<String, Object> {m}({sig}) {{
        String tenantId = support.requirePermission(PERM_SAVE);
        SysD2AiProjection replay = support.findReplay(tenantId, requestKey);
        if (replay != null) {{
            return support.result(support.readJson(replay.getPayloadJson()), replay, true);
        }}
        {t['guard']}
        Map<String, Object> args = new LinkedHashMap<>();
{ARGS_BUILD[cap]}
        args.put("requestKey", requestKey);
        Map<String, Object> delegated = support.delegate(ACTION, tenantId, support.actorId(), args);
        SysD2AiProjection row = support.record(tenantId, support.actorId(), ACTION, {t['biz_ref']},
                support.writeJson(delegated), requestKey);
        support.appendEvent(EVENT, "{obj}", String.valueOf(row.getId()), tenantId,
                Map.of("action", ACTION, "bizRef", {t['biz_ref']}, "dualTrack", true));
        return support.result(delegated, row, false);
    }}"""
    w(SYS / "service/impl" / f"D2{cap}ActionService.java", f"""package org.flowengine.system.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import lombok.RequiredArgsConstructor;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.system.domain.SysD2AiProjection;
import org.flowengine.system.mapper.SysD2AiProjectionMapper;
import org.flowengine.system.service.D2{cap}ActionPort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
{extra_imp}
/** {id_} 真双轨：闸门 + 幂等 + 委派既有领域服务 + AI 侧投影审计，业务状态零自建。 */
@Service
@RequiredArgsConstructor
public class D2{cap}ActionService implements D2{cap}ActionPort {{

    private static final String PERM_LIST = "{plist}";
    private static final String PERM_SAVE = "{psave}";
    private static final String ACTION = "{action}";
    private static final String EVENT = "{event}";
{extra_fld}
    private final SysD2AiProjectionMapper projectionMapper;
    private final D2ActionSupport support;

    @Override
    public List<SysD2AiProjection> query(String status) {{
        String tenantId = support.requirePermission(PERM_LIST);
        return projectionMapper.selectList(new LambdaQueryWrapper<SysD2AiProjection>()
                .eq(SysD2AiProjection::getTenantId, tenantId)
                .eq(SysD2AiProjection::getAction, ACTION)
                .eq(status != null && !status.isBlank(), SysD2AiProjection::getStatus, status)
                .orderByDesc(SysD2AiProjection::getCreatedAt));
    }}

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Map<String, Object> save(String bizKey, String payloadJson, String requestKey) {{
        String tenantId = support.requirePermission(PERM_SAVE);
        SysD2AiProjection replay = support.findReplay(tenantId, requestKey);
        if (replay != null) return support.result(support.readJson(replay.getPayloadJson()), replay, true);
        support.requireNonBlank(bizKey, "D2_BIZ_KEY_REQUIRED", "业务标识不能为空");
        Map<String, Object> args = new LinkedHashMap<>();
        args.put("bizKey", bizKey);
        args.put("payloadJson", payloadJson);
        Map<String, Object> delegated = support.delegate(ACTION, tenantId, support.actorId(), args);
        SysD2AiProjection row = support.record(tenantId, support.actorId(), ACTION, bizKey,
                support.writeJson(delegated), requestKey);
        support.appendEvent(EVENT, "{obj}", String.valueOf(row.getId()), tenantId,
                Map.of("action", ACTION, "bizRef", bizKey, "dualTrack", true));
        return support.result(delegated, row, false);
    }}

{core}
}}""")

    # Port：query 返回投影列表
    port_sig = f"    Map<String, Object> {m}({sig});"
    w(SYS / "service" / f"D2{cap}ActionPort.java", f"""package org.flowengine.system.service;

import org.flowengine.system.domain.SysD2AiProjection;

import java.util.List;
import java.util.Map;

/** {id_} 真双轨能力端口。 */
public interface D2{cap}ActionPort {{

    List<SysD2AiProjection> query(String status);

    Map<String, Object> save(String bizKey, String payloadJson, String requestKey);

{port_sig}
}}""")

    # Controller：复用既有真实权限码
    ctl_args = ", ".join(f'str(body.get("{p}"))' if p != "meetingId" and p != "fileId" and p != "sessionId"
                         else f'longNum(body.get("{p}"))'
                         for p in sig.split("String ")[0].split(", ") if p.strip())
    # 生成调用参数：按签名参数列表逐个映射
    param_names = []
    if sig.strip():
        for decl in sig.split(", "):
            pname = decl.strip().split()[-1]
            param_names.append(pname)
    call_args = []
    for decl in (sig.split(", ") if sig.strip() else []):
        ptype, pname = decl.strip().rsplit(" ", 1)
        if ptype == "Long":
            call_args.append(f'longNum(body.get("{pname}"))')
        else:
            call_args.append(f'str(body.get("{pname}"))')
    # requestKey 作为最后一个参数
    method_path = {
        "Workbench": "/ai-view", "CollabTaskLifecycle": "/create-task", "PersonalSpace": "/summary",
        "Schedule": "/create-schedule", "Meeting": "/archive-meeting", "RoomBooking": "/book-room",
        "Im": "/draft-reply", "Notice": "/publish-policy", "FileAsset": "/rename-file",
        "InfoContent": "/ai-draft", "QaCommunity": "/ai-answer", "ExamLearning": "/submit-exam",
    }[cap]
    w(SYS / "controller/system" / f"D2{cap}GovernanceController.java", f"""package org.flowengine.system.controller.system;

import cn.dev33.satoken.annotation.SaCheckPermission;
import lombok.RequiredArgsConstructor;
import org.flowengine.common.core.domain.R;
import org.flowengine.system.domain.SysD2AiProjection;
import org.flowengine.system.service.D2{cap}ActionPort;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

/** {id_} 真双轨 API：复用既有业务权限码，委派确定性领域服务。 */
@RequiredArgsConstructor
@RestController
@RequestMapping("/d2/{cap.lower()}")
public class D2{cap}GovernanceController {{

    private final D2{cap}ActionPort port;

    @SaCheckPermission("{plist}")
    @GetMapping("/list")
    public R<List<SysD2AiProjection>> list(@RequestParam(required = false) String status) {{
        return R.ok(port.query(status));
    }}

    @SaCheckPermission("{psave}")
    @PostMapping("/save")
    public R<Map<String, Object>> save(@RequestBody Map<String, Object> body) {{
        return R.ok(port.save(str(body.get("bizKey")), str(body.get("payloadJson")), str(body.get("requestKey"))));
    }}

    @SaCheckPermission("{psave}")
    @PostMapping("{method_path}")
    public R<Map<String, Object>> {m}(@RequestBody Map<String, Object> body) {{
        return R.ok(port.{m}({", ".join(call_args)}));
    }}

    private String str(Object value) {{ return value == null ? null : String.valueOf(value); }}
    private Long longNum(Object value) {{
        return value == null ? null : (value instanceof Number n ? n.longValue() : Long.valueOf(String.valueOf(value)));
    }}
}}""")
    return cap, id_, plist, psave


def main():
    out = [gen(t) for t in TASKS]
    print("regenerated", len(out), "D2 dual-track services")


if __name__ == "__main__":
    main()

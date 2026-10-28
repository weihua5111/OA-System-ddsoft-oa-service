package org.flowengine.appfa.compat.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 20261027-chenweihua-appfa学习记录系统（自 srjeeping jeespring-web learning 五控制器 1:1 迁移）。
 * 表为本次重建的 learning_record / learning_config / parent_rating / fa_learning_system_config。
 * 响应口径与旧实现一致：手写 Map{code(数字0=成功),message,data}——appfa edit-form/management 按
 * code===0||success 判定，view-detail 还兼容 code===200；错误码 5001/5002 也按旧值返回。
 * 时间戳/日期列一律 to_char 成 yyyy-MM-dd / yyyy-MM-dd HH:mm:ss 字符串，对齐旧 JSON 形态。
 */
@Slf4j
@RequiredArgsConstructor
@RestController
@RequestMapping("/fa/api/learning")
public class FaLearningController {

    // 学生学科清单与颜色规则是旧实现的硬编码业务规则（家庭账号写死），原样保留
    private static final List<String> ZHIYING_SUBJECTS = List.of("语文", "数学", "英语", "道法", "历史", "地理", "生物", "其他");
    private static final List<String> JUNYI_SUBJECTS = List.of("语文", "数学", "英语");
    private static final List<String> CORE_SUBJECTS = List.of("语文", "数学", "英语");

    private final JdbcTemplate jdbcTemplate;

    /** 提交学习记录：POST /fa/api/learning/record/submit（upsert + 旧校验规则） */
    @PostMapping("/record/submit")
    public Map<String, Object> submitRecord(@RequestBody Map<String, Object> body) {
        Map<String, Object> out = new LinkedHashMap<>();
        try {
            String studentName = str(body.get("studentName"));
            String recordDate = str(body.get("recordDate"));
            String subject = str(body.get("subject"));
            if (studentName == null || recordDate == null || subject == null) {
                out.put("code", 5001);
                out.put("message", "学生姓名、日期、学科不能为空");
                out.put("data", null);
                return out;
            }
            validateStudentSubject(studentName, subject);
            // 旧规则：距记录日 >1 天需 allowLateSubmit；已有记录再提交需 allowEdit
            LocalDate rd = LocalDate.parse(recordDate);
            if (java.time.temporal.ChronoUnit.DAYS.between(rd, LocalDate.now()) > 1) {
                requireConfigFlag(studentName, recordDate, "allow_late_submit",
                    "提交时间超出允许范围，请联系管理员开启补交权限");
            }
            Long existing = jdbcTemplate.queryForObject(
                "select count(*) from learning_record where student_name = ? and record_date = ?::date and subject = ?",
                Long.class, studentName, recordDate, subject);
            if (existing != null && existing > 0) {
                requireConfigFlag(studentName, recordDate, "allow_edit",
                    "今天已经提交过了，如果想修改请联系管理员开启编辑权限");
            }

            String sql = """
                insert into learning_record (student_name, record_date, subject, has_class,
                    knowledge_points, difficult_points, summary, unknown_points,
                    knowledge_points_attachments, difficult_points_attachments,
                    summary_attachments, unknown_points_attachments,
                    start_time, end_time, has_unknown, all_known, solution, self_rating,
                    study_status, self_review, study_photo_urls, homework_photo_urls,
                    homework_description, completion_status, other_photo_urls, vocabulary_photo_urls,
                    submit_time, create_time, update_time)
                values (?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,now(),now())
                on conflict (student_name, record_date, subject) do update set
                    has_class = excluded.has_class,
                    knowledge_points = excluded.knowledge_points,
                    difficult_points = excluded.difficult_points,
                    summary = excluded.summary,
                    unknown_points = excluded.unknown_points,
                    knowledge_points_attachments = excluded.knowledge_points_attachments,
                    difficult_points_attachments = excluded.difficult_points_attachments,
                    summary_attachments = excluded.summary_attachments,
                    unknown_points_attachments = excluded.unknown_points_attachments,
                    start_time = excluded.start_time,
                    end_time = excluded.end_time,
                    has_unknown = excluded.has_unknown,
                    all_known = excluded.all_known,
                    solution = excluded.solution,
                    self_rating = excluded.self_rating,
                    study_status = excluded.study_status,
                    self_review = excluded.self_review,
                    study_photo_urls = excluded.study_photo_urls,
                    homework_photo_urls = excluded.homework_photo_urls,
                    homework_description = excluded.homework_description,
                    completion_status = excluded.completion_status,
                    other_photo_urls = excluded.other_photo_urls,
                    vocabulary_photo_urls = excluded.vocabulary_photo_urls,
                    submit_time = now(), update_time = now()
                """;
            jdbcTemplate.update(sql,
                studentName, recordDate, subject, boolToSmallint(body.get("hasClass")),
                str(body.get("knowledgePoints")), str(body.get("difficultPoints")),
                str(body.get("summary")), str(body.get("unknownPoints")),
                str(body.get("knowledgePointsAttachments")), str(body.get("difficultPointsAttachments")),
                str(body.get("summaryAttachments")), str(body.get("unknownPointsAttachments")),
                str(body.get("startTime")), str(body.get("endTime")),
                boolToSmallint(body.get("hasUnknown")), boolToSmallint(body.get("allKnown")),
                str(body.get("solution")), intOrNull(body.get("selfRating")),
                str(body.get("studyStatus")), str(body.get("selfReview")),
                str(body.get("studyPhotoUrls")), str(body.get("homeworkPhotoUrls")),
                str(body.get("homeworkDescription")), str(body.get("completionStatus")),
                str(body.get("otherPhotoUrls")), str(body.get("vocabularyPhotoUrls")));
            out.put("code", 0);
            out.put("message", "提交成功");
            out.put("data", null);
        } catch (IllegalArgumentException e) {
            out.put("code", 5001);
            out.put("message", e.getMessage());
            out.put("data", null);
        } catch (Exception e) {
            log.error("[FaLearning] submit失败", e);
            out.put("code", 5001);
            out.put("message", "提交失败：" + e.getMessage());
            out.put("data", null);
        }
        return out;
    }

    /** 查询学习记录：GET /fa/api/learning/record/query?studentName=&recordDate=&subject= */
    @GetMapping("/record/query")
    public Map<String, Object> queryRecord(@RequestParam String studentName,
                                           @RequestParam String recordDate,
                                           @RequestParam(required = false) String subject) {
        Map<String, Object> out = new LinkedHashMap<>();
        try {
            String sql = "select *, to_char(record_date,'yyyy-mm-dd') as record_date_str from learning_record "
                + "where student_name = ? and record_date = ?::date and subject = ? limit 1";
            List<Map<String, Object>> rows = jdbcTemplate.query(sql,
                (rs, i) -> recordToVo(rs), studentName, recordDate, subject);
            out.put("code", 0);
            out.put("message", rows.isEmpty() ? "无记录" : "查询成功");
            out.put("data", rows.isEmpty() ? null : rows.get(0));
        } catch (Exception e) {
            out.put("code", 5001);
            out.put("message", "查询失败：" + e.getMessage());
            out.put("data", null);
        }
        return out;
    }

    /** 日历状态：GET /fa/api/learning/record/status?studentName=&startDate=&endDate= */
    @GetMapping("/record/status")
    public Map<String, Object> recordStatus(@RequestParam String studentName,
                                            @RequestParam String startDate,
                                            @RequestParam String endDate) {
        Map<String, Object> out = new LinkedHashMap<>();
        try {
            LocalDate from = LocalDate.parse(startDate);
            LocalDate to = LocalDate.parse(endDate);
            List<Map<String, Object>> records = jdbcTemplate.queryForList(
                "select to_char(record_date,'yyyy-mm-dd') as record_date, subject, has_class, submit_time "
                + "from learning_record where student_name = ? and record_date between ?::date and ?::date",
                studentName, startDate, endDate);
            List<Map<String, Object>> configs = jdbcTemplate.queryForList(
                "select to_char(config_date,'yyyy-mm-dd') as config_date, allow_late_submit, manual_color "
                + "from learning_config where student_name = ? and config_date between ?::date and ?::date",
                studentName, startDate, endDate);

            List<String> subjects = getStudentSubjects(studentName);
            List<Map<String, Object>> result = new ArrayList<>();
            for (LocalDate d = from; !d.isAfter(to); d = d.plusDays(1)) {
                final String dateStr = d.format(DateTimeFormatter.ISO_LOCAL_DATE);
                Map<String, Object> vo = new LinkedHashMap<>();
                vo.put("date", dateStr);
                List<Map<String, Object>> dayRecords = records.stream()
                    .filter(r -> dateStr.equals(r.get("record_date"))).toList();
                Map<String, Object> subjectStatus = new LinkedHashMap<>();
                Map<String, Object> noClassSubjects = new LinkedHashMap<>();
                for (String s : subjects) {
                    Map<String, Object> rec = dayRecords.stream()
                        .filter(r -> s.equals(r.get("subject"))).findFirst().orElse(null);
                    if (rec != null) {
                        subjectStatus.put(s, true);
                        Object hasClass = rec.get("has_class");
                        if (hasClass != null && ((Number) hasClass).intValue() == 0) {
                            noClassSubjects.put(s, true);
                        }
                    } else {
                        subjectStatus.put(s, false);
                    }
                }
                vo.put("subjects", subjectStatus);
                vo.put("noClassSubjects", noClassSubjects);

                // 补交标记：submit_time 与 record_date 差 ≥1 天 / >1 天（旧规则）
                boolean hasLateSubmit = false;
                boolean hasAllowedLateSubmit = false;
                for (Map<String, Object> rec : dayRecords) {
                    Object st = rec.get("submit_time");
                    if (st instanceof java.sql.Timestamp ts) {
                        long diffDays = java.time.temporal.ChronoUnit.DAYS.between(
                            d, ts.toLocalDateTime().toLocalDate());
                        if (diffDays >= 1) {
                            hasLateSubmit = true;
                        }
                        if (diffDays > 1) {
                            hasAllowedLateSubmit = true;
                        }
                    }
                }
                vo.put("hasLateSubmit", hasLateSubmit);
                vo.put("hasAllowedLateSubmit", hasAllowedLateSubmit);

                Map<String, Object> config = configs.stream()
                    .filter(c -> dateStr.equals(c.get("config_date"))).findFirst().orElse(null);
                vo.put("manualColor", config == null ? null : config.get("manual_color"));
                vo.put("hasConfig", config != null);
                vo.put("color", calculateColor(studentName, subjectStatus));
                result.add(vo);
            }
            out.put("code", 0);
            out.put("message", "查询成功");
            out.put("data", result);
        } catch (Exception e) {
            out.put("code", 5001);
            out.put("message", "查询失败：" + e.getMessage());
            out.put("data", null);
        }
        return out;
    }

    /** 保存配置：POST /fa/api/learning/config/save {studentName,configDate,subject,allowEdit?,allowLateSubmit?,manualColor?} */
    @PostMapping("/config/save")
    public Map<String, Object> saveConfig(@RequestBody Map<String, Object> body) {
        Map<String, Object> out = new LinkedHashMap<>();
        try {
            String studentName = str(body.get("studentName"));
            String configDate = str(body.get("configDate"));
            String subject = body.get("subject") == null ? "" : String.valueOf(body.get("subject"));
            if (studentName == null || configDate == null) {
                out.put("code", 5001);
                out.put("message", "学生姓名和日期不能为空");
                out.put("data", null);
                return out;
            }
            // 与旧实现一致：按（学生,日期,学科）upsert，只覆盖传入的开关位
            Long exists = jdbcTemplate.queryForObject(
                "select count(*) from learning_config where student_name = ? and config_date = ?::date and subject = ?",
                Long.class, studentName, configDate, subject);
            if (exists == null || exists == 0) {
                jdbcTemplate.update(
                    "insert into learning_config (student_name, config_date, subject, allow_late_submit, allow_edit, manual_color, create_time, update_time) "
                    + "values (?,?,?,coalesce(?,false),coalesce(?,false),?,now(),now())",
                    studentName, configDate, subject,
                    boolToSmallint(body.get("allowLateSubmit")), boolToSmallint(body.get("allowEdit")),
                    str(body.get("manualColor")));
            } else {
                StringBuilder upd = new StringBuilder("update learning_config set update_time = now()");
                List<Object> args = new ArrayList<>();
                if (body.containsKey("allowLateSubmit")) {
                    upd.append(", allow_late_submit = ?");
                    args.add(boolToSmallint(body.get("allowLateSubmit")));
                }
                if (body.containsKey("allowEdit")) {
                    upd.append(", allow_edit = ?");
                    args.add(boolToSmallint(body.get("allowEdit")));
                }
                if (body.containsKey("manualColor")) {
                    upd.append(", manual_color = ?");
                    args.add(str(body.get("manualColor")));
                }
                upd.append(" where student_name = ? and config_date = ?::date and subject = ?");
                args.add(studentName);
                args.add(configDate);
                args.add(subject);
                jdbcTemplate.update(upd.toString(), args.toArray());
            }
            out.put("code", 0);
            out.put("message", "保存成功");
            out.put("data", null);
        } catch (Exception e) {
            out.put("code", 5001);
            out.put("message", "保存失败：" + e.getMessage());
            out.put("data", null);
        }
        return out;
    }

    /** 查询配置：GET /fa/api/learning/config/query?studentName=&configDate=&subject= */
    @GetMapping("/config/query")
    public Map<String, Object> queryConfig(@RequestParam String studentName,
                                           @RequestParam String configDate,
                                           @RequestParam(required = false) String subject) {
        Map<String, Object> out = new LinkedHashMap<>();
        try {
            String subj = subject == null ? "" : subject;
            List<Map<String, Object>> rows = jdbcTemplate.query(
                "select id, student_name, to_char(config_date,'yyyy-mm-dd') as config_date, subject, "
                + "allow_late_submit, allow_edit, manual_color from learning_config "
                + "where student_name = ? and config_date = ?::date and subject = ? limit 1",
                (rs, i) -> {
                    Map<String, Object> m = new LinkedHashMap<>();
                    m.put("id", rs.getObject("id"));
                    m.put("studentName", rs.getString("student_name"));
                    m.put("configDate", rs.getString("config_date"));
                    m.put("subject", rs.getString("subject"));
                    m.put("allowLateSubmit", truthy(rs.getObject("allow_late_submit")));
                    m.put("allowEdit", truthy(rs.getObject("allow_edit")));
                    m.put("manualColor", rs.getString("manual_color"));
                    return m;
                }, studentName, configDate, subj);
            // 查询接口旧版不做日期归一（appfa 管理端 listConfigs 之外都带 subject=''）；无记录返回 null data
            out.put("code", 0);
            out.put("message", rows.isEmpty() ? "无配置" : "查询成功");
            out.put("data", rows.isEmpty() ? null : rows.get(0));
        } catch (Exception e) {
            out.put("code", 5001);
            out.put("message", "查询失败：" + e.getMessage());
            out.put("data", null);
        }
        return out;
    }

    /** 配置列表（管理）：GET /fa/api/learning/config/list */
    @GetMapping("/config/list")
    public Map<String, Object> listConfigs() {
        Map<String, Object> out = new LinkedHashMap<>();
        List<Map<String, Object>> rows = jdbcTemplate.query(
            "select id, student_name, to_char(config_date,'yyyy-mm-dd') as config_date, subject, "
            + "allow_late_submit, allow_edit, manual_color from learning_config order by config_date desc",
            (rs, i) -> {
                Map<String, Object> m = new LinkedHashMap<>();
                m.put("id", rs.getObject("id"));
                m.put("studentName", rs.getString("student_name"));
                m.put("configDate", rs.getString("config_date"));
                m.put("subject", rs.getString("subject"));
                m.put("allowLateSubmit", truthy(rs.getObject("allow_late_submit")));
                m.put("allowEdit", truthy(rs.getObject("allow_edit")));
                m.put("manualColor", rs.getString("manual_color"));
                return m;
            });
        out.put("code", 0);
        out.put("message", "查询成功");
        out.put("data", rows);
        return out;
    }

    /** 删除配置：POST /fa/api/learning/config/delete {id} */
    @PostMapping("/config/delete")
    public Map<String, Object> deleteConfig(@RequestBody Map<String, Object> body) {
        Map<String, Object> out = new LinkedHashMap<>();
        Object id = body.get("id");
        if (id == null) {
            out.put("code", 5001);
            out.put("message", "ID不能为空");
            return out;
        }
        int n = jdbcTemplate.update("delete from learning_config where id = ?::bigint", String.valueOf(id));
        out.put("code", n > 0 ? 0 : 5001);
        out.put("message", n > 0 ? "删除成功" : "配置不存在");
        return out;
    }

    /** 管理密码校验：POST /fa/api/learning/config/verify-management {password} */
    @PostMapping("/config/verify-management")
    public Map<String, Object> verifyManagement(@RequestBody Map<String, Object> body) {
        Map<String, Object> out = new LinkedHashMap<>();
        String stored = jdbcTemplate.query(
            "select config_value from fa_learning_system_config where config_key = 'management_password'",
            rs -> rs.next() ? rs.getString(1) : "123456");
        boolean ok = stored != null && stored.equals(str(body.get("password")));
        out.put("code", ok ? 0 : 5003);
        out.put("message", ok ? "验证成功" : "管理密码错误");
        out.put("data", ok);
        return out;
    }

    /**
     * 家长评分提交：POST /fa/api/learning/rating/submit {studentName,ratingDate,rating,password}
     * <p>
     * 20261028-安全整改（BUG-004，审计 P0）：移除 skipPasswordCheck 跳过开关。
     * 原实现客户端传 skipPasswordCheck=true 即可绕过 rating_password 校验直接写库，
     * 属认证绕过后门；现一律按存储口令校验（未配置口令时保持旧匿名口径）。
     */
    @PostMapping("/rating/submit")
    public Map<String, Object> submitRating(@RequestBody Map<String, Object> body) {
        Map<String, Object> out = new LinkedHashMap<>();
        try {
            String stored = jdbcTemplate.query(
                "select config_value from fa_learning_system_config where config_key = 'rating_password'",
                rs -> rs.next() ? rs.getString(1) : "123456");
            if (stored != null && !stored.equals(str(body.get("password")))) {
                // 旧 ParentRatingServiceImpl 密码错走 submitRating=false → code 4006「提交失败」
                out.put("code", 4006);
                out.put("message", "提交失败");
                out.put("data", null);
                return out;
            }
            // 旧实现支持 timestamp(Long) 或 yyyy-MM-dd 字符串两种日期形态（appfa edit-form/view-detail 传 getTime()）
            String ratingDate = normalizeDateParam(body.get("ratingDate"));
            if (ratingDate == null) {
                out.put("code", 4006);
                out.put("message", "日期格式错误");
                out.put("data", null);
                return out;
            }
            jdbcTemplate.update(
                "insert into parent_rating (student_name, rating_date, rating, create_time, update_time) values (?,?,?,now(),now()) "
                + "on conflict (student_name, rating_date) do update set rating = excluded.rating, update_time = now()",
                str(body.get("studentName")), ratingDate, intOrNull(body.get("rating")));
            out.put("code", 0);
            out.put("message", "评分成功");
            out.put("data", null);
        } catch (Exception e) {
            out.put("code", 5001);
            out.put("message", "评分失败：" + e.getMessage());
            out.put("data", null);
        }
        return out;
    }

    /** 家长评分查询：GET /fa/api/learning/rating/query?studentName=&ratingDate= */
    @GetMapping("/rating/query")
    public Map<String, Object> queryRating(@RequestParam String studentName, @RequestParam String ratingDate) {
        Map<String, Object> out = new LinkedHashMap<>();
        Map<String, Object> row = jdbcTemplate.query(
            "select rating from parent_rating where student_name = ? and rating_date = ?::date limit 1",
            rs -> {
                if (!rs.next()) {
                    return null;
                }
                // LinkedHashMap：rating 列可为 null，Map.of 会 NPE
                Map<String, Object> m = new LinkedHashMap<>();
                m.put("rating", rs.getObject("rating"));
                return m;
            },
            studentName, ratingDate);
        out.put("code", 0);
        out.put("message", row == null ? "暂无评分" : "查询成功");
        out.put("data", row);
        return out;
    }

    /**
     * 系统配置更新：POST /fa/api/learning/system/config/update {configKey,configValue,description,password(管理密码)}
     * <p>
     * 20261028-安全整改（BUG-004，审计 P0）：更新必须携带当前 management_password。
     * 原实现无任何校验，匿名可覆写任意系统配置（含管理口令本身），已实测复现；
     * 现按 verify-management 同口径比对（未初始化时默认 123456，与旧行为一致）。
     */
    @PostMapping("/system/config/update")
    public Map<String, Object> updateSystemConfig(@RequestBody Map<String, Object> body) {
        Map<String, Object> out = new LinkedHashMap<>();
        String key = str(body.get("configKey"));
        String value = str(body.get("configValue"));
        if (key == null || value == null) {
            out.put("code", 5001);
            out.put("message", "configKey与configValue不能为空");
            return out;
        }
        String stored = jdbcTemplate.query(
            "select config_value from fa_learning_system_config where config_key = 'management_password'",
            rs -> rs.next() ? rs.getString(1) : "123456");
        if (stored == null || !stored.equals(str(body.get("password")))) {
            out.put("code", 5003);
            out.put("message", "管理密码错误");
            return out;
        }
        jdbcTemplate.update(
            "insert into fa_learning_system_config (config_key, config_value, description, update_time) values (?,?,?,now()) "
            + "on conflict (config_key) do update set config_value = excluded.config_value, description = excluded.description, update_time = now()",
            key, value, str(body.get("description")));
        out.put("code", 0);
        out.put("message", "更新成功");
        return out;
    }

    /**
     * 系统配置查询：GET /fa/api/learning/system/config/query?configKey=
     * <p>
     * 20261028-安全整改（BUG-004，审计 P0）：口令类配置不再返回明文。
     * 原实现匿名即可读到 management_password 明文（已实测复现），直接撬开 verify-management
     * 与系统配置更新两道闸；现对名称含 password/secret 的键一律屏蔽 configValue，仅返回是否存在。
     */
    @GetMapping("/system/config/query")
    public Map<String, Object> querySystemConfig(@RequestParam String configKey) {
        Map<String, Object> out = new LinkedHashMap<>();
        boolean sensitive = configKey != null
            && configKey.toLowerCase(java.util.Locale.ROOT).contains("password")
            || (configKey != null && configKey.toLowerCase(java.util.Locale.ROOT).contains("secret"));
        Map<String, Object> row = jdbcTemplate.query(
            "select config_key, config_value, description from fa_learning_system_config where config_key = ?",
            rs -> {
                if (!rs.next()) {
                    return null;
                }
                // LinkedHashMap：description 列可空，Map.of 对 null 值直接 NPE
                Map<String, Object> m = new LinkedHashMap<>();
                m.put("configKey", rs.getString("config_key"));
                m.put("configValue", sensitive ? null : rs.getString("config_value"));
                m.put("description", rs.getString("description"));
                return m;
            },
            configKey);
        out.put("code", 0);
        out.put("message", row == null ? "无此配置" : "查询成功");
        out.put("data", row);
        return out;
    }

    // ==================== 私有工具（旧校验规则原样迁移） ====================

    private void validateStudentSubject(String studentName, String subject) {
        if ("陈俊伊".equals(studentName) && !JUNYI_SUBJECTS.contains(subject)) {
            throw new IllegalArgumentException("该学生不支持提交此学科");
        }
        if ("陈芷莹".equals(studentName) && !ZHIYING_SUBJECTS.contains(subject)) {
            throw new IllegalArgumentException("该学生不支持提交此学科");
        }
    }

    private void requireConfigFlag(String studentName, String date, String column, String errMsg) {
        Long ok = jdbcTemplate.queryForObject(
            "select count(*) from learning_config where student_name = ? and config_date = ?::date and "
            + column + " = 1 limit 1", Long.class, studentName, date);
        if (ok == null || ok == 0) {
            throw new IllegalArgumentException(errMsg);
        }
    }

    private static List<String> getStudentSubjects(String studentName) {
        if ("陈芷莹".equals(studentName)) {
            return ZHIYING_SUBJECTS;
        }
        if ("陈俊伊".equals(studentName)) {
            return JUNYI_SUBJECTS;
        }
        return List.of();
    }

    private static String calculateColor(String studentName, Map<String, Object> subjectStatus) {
        boolean allNotSubmitted = subjectStatus.values().stream().noneMatch(Boolean.TRUE::equals);
        if (allNotSubmitted) {
            return "#efefef";
        }
        if ("陈芷莹".equals(studentName)) {
            boolean coreAll = CORE_SUBJECTS.stream().allMatch(s -> Boolean.TRUE.equals(subjectStatus.get(s)));
            if (!coreAll) {
                return "red";
            }
            boolean all = subjectStatus.values().stream().allMatch(Boolean.TRUE::equals);
            return all ? "green" : "orange";
        }
        if ("陈俊伊".equals(studentName)) {
            boolean all = JUNYI_SUBJECTS.stream().allMatch(s -> Boolean.TRUE.equals(subjectStatus.get(s)));
            return all ? "green" : "red";
        }
        return "black";
    }

    /** 记录行 → appfa edit-form 消费的 record 字段集（camelCase + 布尔化） */
    private static Map<String, Object> recordToVo(java.sql.ResultSet rs) throws java.sql.SQLException {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", rs.getObject("id"));
        m.put("studentName", rs.getString("student_name"));
        m.put("recordDate", rs.getString("record_date_str"));
        m.put("subject", rs.getString("subject"));
        m.put("hasClass", truthy(rs.getObject("has_class")));
        m.put("knowledgePoints", rs.getString("knowledge_points"));
        m.put("difficultPoints", rs.getString("difficult_points"));
        m.put("summary", rs.getString("summary"));
        m.put("unknownPoints", rs.getString("unknown_points"));
        m.put("knowledgePointsAttachments", rs.getString("knowledge_points_attachments"));
        m.put("difficultPointsAttachments", rs.getString("difficult_points_attachments"));
        m.put("summaryAttachments", rs.getString("summary_attachments"));
        m.put("unknownPointsAttachments", rs.getString("unknown_points_attachments"));
        m.put("startTime", rs.getString("start_time"));
        m.put("endTime", rs.getString("end_time"));
        m.put("hasUnknown", truthy(rs.getObject("has_unknown")));
        m.put("allKnown", truthy(rs.getObject("all_known")));
        m.put("solution", rs.getString("solution"));
        m.put("selfRating", rs.getObject("self_rating"));
        m.put("studyStatus", rs.getString("study_status"));
        m.put("selfReview", rs.getString("self_review"));
        m.put("studyPhotoUrls", rs.getString("study_photo_urls"));
        m.put("homeworkPhotoUrls", rs.getString("homework_photo_urls"));
        m.put("homeworkDescription", rs.getString("homework_description"));
        m.put("completionStatus", rs.getString("completion_status"));
        m.put("otherPhotoUrls", rs.getString("other_photo_urls"));
        m.put("vocabularyPhotoUrls", rs.getString("vocabulary_photo_urls"));
        java.sql.Timestamp st = rs.getTimestamp("submit_time");
        m.put("submitTime", st == null ? null : new java.text.SimpleDateFormat("yyyy-MM-dd HH:mm:ss").format(st));
        return m;
    }

    private static Object boolToSmallint(Object v) {
        if (v == null) {
            return null;
        }
        if (v instanceof Boolean b) {
            return b ? 1 : 0;
        }
        String s = String.valueOf(v);
        if ("true".equalsIgnoreCase(s) || "1".equals(s)) {
            return 1;
        }
        if ("false".equalsIgnoreCase(s) || "0".equals(s)) {
            return 0;
        }
        return null;
    }

    private static boolean truthy(Object v) {
        if (v == null) {
            return false;
        }
        if (v instanceof Boolean b) {
            return b;
        }
        if (v instanceof Number n) {
            return n.intValue() == 1;
        }
        String s = String.valueOf(v);
        return "1".equals(s) || "true".equalsIgnoreCase(s);
    }

    private static Integer intOrNull(Object v) {
        if (v == null) {
            return null;
        }
        try {
            return Integer.valueOf(String.valueOf(v));
        } catch (NumberFormatException e) {
            return null;
        }
    }

    /** 日期参数归一：epoch 毫秒（Number/数字串）或 ISO yyyy-MM-dd 串 → yyyy-MM-dd */
    private static String normalizeDateParam(Object v) {
        if (v == null) {
            return null;
        }
        String s = String.valueOf(v);
        if (s.matches("\\d{12,13}")) {
            return java.time.Instant.ofEpochMilli(Long.parseLong(s))
                .atZone(java.time.ZoneId.systemDefault()).toLocalDate()
                .format(DateTimeFormatter.ISO_LOCAL_DATE);
        }
        if (s.matches("\\d{4}-\\d{2}-\\d{2}")) {
            return s;
        }
        return null;
    }

    private static String str(Object v) {
        return v == null ? null : String.valueOf(v);
    }

    private static String nullSafe(Object v) {
        return v == null ? null : String.valueOf(v);
    }
}

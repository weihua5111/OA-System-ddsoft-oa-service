package org.flowengine.workflow.application.workflow.converter;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.utils.SqlIdentifierUtils;
import org.flowengine.common.system.domain.vo.SysOssVo;
import org.flowengine.common.system.service.ISysOssService;
import org.flowengine.workflow.application.workflow.vo.OpinionFrontendVO;
import org.flowengine.workflow.infrastructure.workflow.persistence.OpinionPO;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.autoconfigure.condition.ConditionalOnBean;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * 审批意见 → 前端 VO 转换器
 *
 * 20260729-新增：把 OpinionPO 转成 ruoyi-plus-soybean-master FlowOpinionItem 要求的字段名格式。
 * 用 MapStruct 的话需要建 PO↔VO 的同名字段；这里手写更直观（字段名映射关系复杂）。
 *
 * 20260729-增强：注入 JdbcTemplate 和 ISysOssService 用于补齐头像 photo 字段
 * （sys_user.avatar 是 ossId，需要通过 SysOssService.getById 拿到 url）。
 */
@Slf4j
@Component
public class OpinionFrontendConverter {

    private static final ObjectMapper OBJECT_MAPPER = new ObjectMapper();

    private final JdbcTemplate jdbcTemplate;
    
    @Autowired(required = false)
    private ISysOssService ossService;

    public OpinionFrontendConverter(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    /**
     * 用户资料缓存（避免同一批意见列表重复查询 sys_user）
     * key = loginName / userId（字符串），value = {nickName, avatar, deptName}
     */
    private final Map<String, UserProfile> userProfileCache = new HashMap<>();

    private record UserProfile(String userName, String photo, String department) {}

    public OpinionFrontendVO toFrontendVO(OpinionPO po) {
        if (po == null) return null;
        OpinionFrontendVO vo = new OpinionFrontendVO();
        vo.setId(po.getOpinionId());

        // 20260729-增强：username / department / photo 用 sys_user 真实数据填充
        UserProfile profile = resolveUserProfile(po);
        vo.setUsername(profile != null && profile.userName() != null
                ? profile.userName() : po.getUserName());
        vo.setDepartment(profile != null && profile.department() != null
                ? profile.department() : po.getDepartment());
        vo.setPhoto(profile != null ? profile.photo() : null);

        vo.setContent(po.getContent());
        vo.setStartime(po.getStartTime());
        vo.setPostime(po.getPostTime());
        // 耗时：postime - startime 差值
        if (po.getStartTime() != null && po.getPostTime() != null) {
            Duration dur = Duration.between(po.getStartTime(), po.getPostTime());
            long seconds = dur.getSeconds();
            if (seconds < 60) {
                vo.setSpendTime(seconds + "秒");
            } else if (seconds < 3600) {
                vo.setSpendTime((seconds / 60) + "分" + (seconds % 60) + "秒");
            } else {
                vo.setSpendTime((seconds / 3600) + "时" + ((seconds % 3600) / 60) + "分");
            }
        } else {
            vo.setSpendTime("-");
        }
        vo.setApprovalResult(po.getApprovalResult());
        vo.setForceStatus(po.getForceStatus());
        vo.setOpinionType(po.getOpinionType());
        // 解析 attachments JSON 字符串为 List<FlowAttachmentVO>
        vo.setAttachments(parseAttachments(po.getAttachments()));
        // photo / autographPhoto / starNum / starAlias / starAliasColor
        vo.setStarNum(po.getScore() == null ? 0 : po.getScore());
        return vo;
    }

    public List<OpinionFrontendVO> toFrontendVOList(List<OpinionPO> poList) {
        if (poList == null) return Collections.emptyList();
        return poList.stream().map(this::toFrontendVO).toList();
    }

    private List<OpinionFrontendVO.FlowAttachmentVO> parseAttachments(String json) {
        if (json == null || json.isBlank()) return Collections.emptyList();
        try {
            return OBJECT_MAPPER.readValue(json, new TypeReference<List<OpinionFrontendVO.FlowAttachmentVO>>() {});
        } catch (Exception e) {
            log.warn("attachments JSON 解析失败，原值: {}", json, e);
            return Collections.emptyList();
        }
    }

    /**
     * 20260729-增强：根据 OpinionPO 的 loginName/userName 查 sys_user 表的真实资料。
     * 返回的 UserProfile 不为 null 时：username 用 nickName，photo 用 sys_oss.url，department 用 deptName。
     * 缓存命中避免同一列表里多个意见重复查询。
     */
    private UserProfile resolveUserProfile(OpinionPO po) {
        if (jdbcTemplate == null) return null;
        // 1) 取缓存 key：login_name 列存的是 userId，user_name 是登录账号/昵称
        String key = po.getLoginName();
        if (key == null || key.isBlank()) {
            key = po.getUserName();
        }
        if (key == null || key.isBlank()) return null;

        String cacheKey = key + "::" + po.getOpinionId();
        if (userProfileCache.containsKey(cacheKey)) {
            return userProfileCache.get(cacheKey);
        }

        UserProfile profile = null;
        try {
            // 1) 优先按 user_id 查（loginName 是 userId 的常见情况）
            Long numericId = null;
            try {
                String raw = key;
                int colon = raw.indexOf(':');
                if (colon > 0 && colon < raw.length() - 1) {
                    raw = raw.substring(colon + 1);
                }
                numericId = Long.parseLong(raw);
            } catch (NumberFormatException ignore) {
            }

            String nickName = null;
            String avatarOssId = null;
            String deptName = null;

            if (numericId != null) {
                Map<String, Object> row = queryUserRow("user_id", numericId);
                if (row == null) {
                    // 兜底：用 user_name 列查（兼容 userId 是 loginName 的情况）
                    row = queryUserRow("user_name", key);
                }
                if (row != null) {
                    nickName = strVal(row.get("nick_name"));
                    avatarOssId = strVal(row.get("avatar"));
                    deptName = strVal(row.get("department_name"));
                    if (deptName == null || deptName.isBlank()) {
                        deptName = strVal(row.get("dept_name"));
                    }
                }
            } else {
                Map<String, Object> row = queryUserRow("user_name", key);
                if (row != null) {
                    nickName = strVal(row.get("nick_name"));
                    avatarOssId = strVal(row.get("avatar"));
                    deptName = strVal(row.get("department_name"));
                    if (deptName == null || deptName.isBlank()) {
                        deptName = strVal(row.get("dept_name"));
                    }
                }
            }

            String photo = null;
            if (avatarOssId != null && !avatarOssId.isBlank() && ossService != null) {
                try {
                    Long ossId = Long.parseLong(avatarOssId);
                    SysOssVo ossVo = ossService.getById(ossId);
                    if (ossVo != null) {
                        photo = ossVo.getUrl();
                    }
                } catch (NumberFormatException ignore) {
                    // avatar 字段不是 ossId，可能是直接 URL
                    photo = avatarOssId;
                } catch (Exception ex) {
                    log.warn("[OpinionFrontendConverter] avatar ossId 查询失败: ossId={}, err={}", avatarOssId, ex.getMessage());
                }
            }

            profile = new UserProfile(nickName, photo, deptName);
        } catch (Exception e) {
            log.warn("[OpinionFrontendConverter] 查 sys_user 失败: key={}, err={}", key, e.getMessage());
        }
        userProfileCache.put(cacheKey, profile);
        return profile;
    }

    private Map<String, Object> queryUserRow(String column, Object value) {
        if (jdbcTemplate == null) return null;
        // 安全加固（Semgrep SQL_INJECTION）：列名无法参数绑定，拼入前强制走标识符白名单，
        // 确保后续改动传入外部值时也不会形成注入点。
        SqlIdentifierUtils.requireSafeIdentifier(column, "column");
        try {
            List<Map<String, Object>> rows = jdbcTemplate.queryForList(
                    "SELECT user_id, user_name, nick_name, avatar, " +
                            "COALESCE(department_name, dept_name) AS department_name " +
                            "FROM sys_user WHERE " + column + " = ? AND del_flag = 0 LIMIT 1",
                    value);
            if (rows == null || rows.isEmpty()) return null;
            return rows.get(0);
        } catch (Exception e) {
            log.warn("[OpinionFrontendConverter] sys_user 查询失败: column={}, err={}", column, e.getMessage());
            return null;
        }
    }

    private static String strVal(Object v) {
        return v == null ? null : String.valueOf(v);
    }

    // ============================================================
    // 兼容旧调用：保留静态方法作为兜底（已不被 Spring 注入路径使用）
    // ============================================================
    @Deprecated
    public static OpinionFrontendVO toFrontendVOStatic(OpinionPO po) {
        // 静态方法无依赖注入，返回简化版本的VO
        if (po == null) return null;
        OpinionFrontendVO vo = new OpinionFrontendVO();
        vo.setId(po.getId() != null ? po.getId().toString() : null);
        vo.setUsername(po.getUserId());
        vo.setContent(po.getContent());
        vo.setPostime(po.getCreateTime());
        return vo;
    }

    @Deprecated
    public static List<OpinionFrontendVO> toFrontendVOListStatic(List<OpinionPO> poList) {
        if (poList == null) return Collections.emptyList();
        return poList.stream().map(OpinionFrontendConverter::toFrontendVOStatic).toList();
    }
}

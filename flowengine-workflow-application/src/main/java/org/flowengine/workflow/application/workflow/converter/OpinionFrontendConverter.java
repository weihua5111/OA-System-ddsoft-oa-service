package org.flowengine.workflow.application.workflow.converter;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.system.domain.vo.SysOssVo;
import org.flowengine.common.system.service.ISysOssService;
import org.flowengine.workflow.application.workflow.vo.OpinionFrontendVO;
import org.flowengine.workflow.domain.gateway.SysUserProfileGateway;
import org.flowengine.workflow.domain.model.opinion.Opinion;
import org.flowengine.workflow.infrastructure.workflow.persistence.OpinionPO;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;

/**
 * 审批意见 → 前端 VO 转换器
 *
 * 20260729-新增：把 OpinionPO 转成 ruoyi-plus-soybean-master FlowOpinionItem 要求的字段名格式。
 * 用 MapStruct 的话需要建 PO↔VO 的同名字段；这里手写更直观（字段名映射关系复杂）。
 *
 * 20260729-增强：补齐头像 photo 字段
 * （sys_user.avatar 是 ossId，需要通过 SysOssService.getById 拿到 url）。
 *
 * 20261015-P1-5b：原直接注入 JdbcTemplate 查 sys_user，改为依赖 domain 端口
 * {@link SysUserProfileGateway}，SQL 整体下移到 infrastructure 适配器。
 */
@Slf4j
@Component
public class OpinionFrontendConverter {

    private static final ObjectMapper OBJECT_MAPPER = new ObjectMapper();

    /**
     * 系统用户资料网关（domain 端口）。
     *
     * 20261015-P1-5b：替换原先的 JdbcTemplate 直查。本类只关心「拿到昵称/头像/部门」，
     * 不关心底层怎么查，因此端口返回的是扁平的三字段 record。
     */
    private final SysUserProfileGateway sysUserProfileGateway;

    @Autowired(required = false)
    private ISysOssService ossService;

    public OpinionFrontendConverter(SysUserProfileGateway sysUserProfileGateway) {
        this.sysUserProfileGateway = sysUserProfileGateway;
    }

    /**
     * 用户资料缓存（避免同一批意见列表重复查询 sys_user）
     * key = loginName / userId（字符串），value = {nickName, avatar, deptName}
     *
     * <p>20261015-chenweihua：原为 {@code new HashMap<>()}，存在两个问题：
     * <ol>
     *   <li>缓存 key 当时拼了 opinionId，等于每条审批意见写一条永不复用的条目，
     *       而本类是单例 Bean（随 JVM 存活）、只 put 从不清理，条目数随意见总量单调增长，
     *       长期运行必然堆内存持续上涨直至 OOM；</li>
     *   <li>普通 HashMap 被多请求线程并发 containsKey/put，扩容期间存在成环死循环风险。</li>
     * </ol>
     * 改为按用户维度缓存、加容量上限兜底，并用线程安全容器承载。
     */
    private static final int USER_PROFILE_CACHE_MAX_SIZE = 10_000;

    /**
     * 20261018-chenweihua（N1-17/N3-13）：用户资料缓存 TTL = 10 分钟。
     * <p>原 LRU 只在容量达到上限时逐出，容量未满的条目可永久驻留：用户改名、换部门或换头像后，
     * 缓存里的旧昵称/部门/头像会一直展示到 JVM 重启或容量淘汰为止。这里给每条记录带过期时间，
     * 命中时先判龄、过期即视为未命中并回源刷新；LRU 容量上限语义保持不变。
     */
    private static final long USER_PROFILE_CACHE_TTL_MILLIS = Duration.ofMinutes(10).toMillis();

    /**
     * 用户资料缓存。
     *
     * <p>20261015-chenweihua：这里必须用 {@link java.util.LinkedHashMap} 的 accessOrder 模式，
     * 不能再用 ConcurrentHashMap —— 淘汰策略需要「最近访问顺序」，而 ConcurrentHashMap 不记录访问序。
     * 用 {@code synchronizedMap} 包一层保证并发安全：本缓存只做 get/put，单条耗时纳秒级，
     * 竞争开销远小于一次 sys_user 查询，用细粒度锁换 LRU 语义很划算。
     *
     * <p>{@code removeEldestEntry} 在每次 put 后回调，返回 true 即淘汰链表头部（最久未访问的条目），
     * 达到上限时只丢一条而不是整体清空：原实现 {@code size >= MAX 时 clear()} 会把
     * 已经攒满的一万个热点用户一次性全部作废，紧接着的下一批请求全部穿透到数据库，
     * 等于把缓存变成了「周期性批量失效」，并发高峰时会直接把 sys_user 查询压力翻倍。
     */
    private final Map<String, CachedProfile> userProfileCache =
            Collections.synchronizedMap(new java.util.LinkedHashMap<>(256, 0.75f, true) {
                @Override
                protected boolean removeEldestEntry(Map.Entry<String, CachedProfile> eldest) {
                    return size() > USER_PROFILE_CACHE_MAX_SIZE;
                }
            });

    /** 带过期时间的缓存条目：profile 为资料，expireAtMillis 为过期时间戳（epoch millis）。 */
    private record CachedProfile(UserProfile profile, long expireAtMillis) {}

    private record UserProfile(String userName, String photo, String department,
                               String companyName, String postName) {}

    public OpinionFrontendVO toFrontendVO(OpinionPO po) {
        if (po == null) return null;
        return buildVO(po.getOpinionId(), po.getLoginName(), po.getUserName(), po.getDepartment(),
                po.getContent(), po.getStartTime(), po.getPostTime(), po.getApprovalResult(),
                po.getForceStatus(), po.getOpinionType(), po.getAttachments(), po.getScore());
    }

    /**
     * 20261014-A0-2 第 6 批新增：接收领域模型 Opinion（OpinionRepository 端口出参）。
     */
    public OpinionFrontendVO toFrontendVO(Opinion o) {
        if (o == null) return null;
        return buildVO(o.getOpinionId(), o.getLoginName(), o.getUserName(), o.getDepartment(),
                o.getContent(), o.getStartTime(), o.getPostTime(), o.getApprovalResult(),
                o.getForceStatus(), o.getOpinionType(), o.getAttachments(), o.getScore());
    }

    private OpinionFrontendVO buildVO(String opinionId, String loginName, String userName, String department,
                                      String content, LocalDateTime startTime, LocalDateTime postTime,
                                      Integer approvalResult, Integer forceStatus, Integer opinionType,
                                      String attachments, Integer score) {
        OpinionFrontendVO vo = new OpinionFrontendVO();
        vo.setId(opinionId);

        // 20260729-增强：username / department / photo 用 sys_user 真实数据填充
        UserProfile profile = resolveUserProfile(loginName, userName);
        vo.setUsername(profile != null && profile.userName() != null
                ? profile.userName() : userName);
        vo.setDepartment(profile != null && profile.department() != null
                ? profile.department() : department);
        // 20261110-chenweihua：公司 + 职位，前端与部门一起拼成「公司 · 部门 · 职位」展示
        vo.setCompanyName(profile != null ? profile.companyName() : null);
        vo.setPostName(profile != null ? profile.postName() : null);
        vo.setPhoto(profile != null ? profile.photo() : null);

        vo.setContent(content);
        vo.setStartime(startTime);
        vo.setPostime(postTime);
        // 耗时：postime - startime 差值
        if (startTime != null && postTime != null) {
            Duration dur = Duration.between(startTime, postTime);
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
        vo.setApprovalResult(approvalResult);
        vo.setForceStatus(forceStatus);
        vo.setOpinionType(opinionType);
        // 解析 attachments JSON 字符串为 List<FlowAttachmentVO>
        vo.setAttachments(parseAttachments(attachments));
        // photo / autographPhoto / starNum / starAlias / starAliasColor
        vo.setStarNum(score == null ? 0 : score);
        return vo;
    }

    public List<OpinionFrontendVO> toFrontendVOList(List<OpinionPO> poList) {
        if (poList == null) return Collections.emptyList();
        return poList.stream().map(this::toFrontendVO).toList();
    }

    /**
     * 20261014-A0-2 第 6 批新增：领域模型列表 → 前端 VO 列表。
     * 因泛型擦除无法与 PO 版本重载，方法名加 FromDomain 后缀（与 WorkflowPOConverter 命名一致）。
     */
    public List<OpinionFrontendVO> toFrontendVOListFromDomain(List<Opinion> list) {
        if (list == null) return Collections.emptyList();
        return list.stream().map(this::toFrontendVO).toList();
    }

    private List<OpinionFrontendVO.FlowAttachmentVO> parseAttachments(String json) {
        if (json == null || json.isBlank()) return Collections.emptyList();
        try {
            // 20261111-chenweihua：改为手工按 JsonNode 取值。
            // 原来直接 readValue 成 FlowAttachmentVO，只认 @JsonProperty 的名字；
            // 而前端提交意见落库的 JSON 是 {url, name}，一旦别名映射没生效（历史构建/字段改名），
            // url 与文件名都会变成 null，表现就是「意见提交成功，但列表里看不到附件」。
            // 这里显式兼容三种键名，且不依赖任何 Jackson 注解配置。
            JsonNode root = OBJECT_MAPPER.readTree(json);
            if (root == null || !root.isArray()) return Collections.emptyList();
            List<OpinionFrontendVO.FlowAttachmentVO> list = new ArrayList<>(root.size());
            int index = 0;
            for (JsonNode node : root) {
                String url = firstText(node, "fileurl", "fileUrl", "url");
                String name = firstText(node, "filename", "fileName", "name");
                String fileId = firstText(node, "fileId", "id");
                index++;
                if (url == null && name == null) continue;
                OpinionFrontendVO.FlowAttachmentVO att = new OpinionFrontendVO.FlowAttachmentVO();
                att.setId(fileId != null ? fileId : "att-" + index);
                att.setFileId(fileId);
                att.setFileurl(url);
                att.setFilename(name);
                JsonNode sizeNode = node.get("fileSize");
                att.setFileSize(sizeNode != null && sizeNode.isNumber() ? sizeNode.asLong() : null);
                list.add(att);
            }
            return list;
        } catch (Exception e) {
            log.warn("attachments JSON 解析失败，原值: {}", json, e);
            return Collections.emptyList();
        }
    }

    /** 按候选键名依次取第一个非空文本值，全部缺失返回 null */
    private static String firstText(JsonNode node, String... keys) {
        for (String key : keys) {
            JsonNode value = node.get(key);
            if (value != null && !value.isNull()) {
                String text = value.asText();
                if (text != null && !text.isBlank()) return text;
            }
        }
        return null;
    }

    /**
     * 20260729-增强：根据 loginName/userName 查 sys_user 表的真实资料。
     * 返回的 UserProfile 不为 null 时：username 用 nickName，photo 用 sys_oss.url，department 用 deptName。
     * 缓存命中避免同一列表里多个意见重复查询。
     */
    private UserProfile resolveUserProfile(String loginName, String userName) {
        // 1) 取缓存 key：login_name 列存的是 userId，user_name 是登录账号/昵称
        String key = loginName;
        if (key == null || key.isBlank()) {
            key = userName;
        }
        if (key == null || key.isBlank()) return null;

        // 20261015-chenweihua：key 不再拼接 opinionId。
        // 用户资料是「按人」的数据，与具体哪条意见无关；把 opinionId 拼进 key 会让同一用户
        // 在不同意见下反复写入，缓存命中率恒为 0 且条目数随意见总量无限增长。
        String cacheKey = key;
        CachedProfile cached = userProfileCache.get(cacheKey);
        if (cached != null) {
            if (cached.expireAtMillis() > System.currentTimeMillis()) {
                return cached.profile();
            }
            // 已过期：视为未命中并懒删除该条目，随后回源刷新；不做批量清扫。
            userProfileCache.remove(cacheKey);
        }

        UserProfile profile = null;
        try {
            // 20261015-P1-5b：原先在这里自己解析 userId 形态、分两次查 user_id / user_name 列、
            // 并自行处理 department_name 与 dept_name 的回落。这些查询细节已整体下移到
            // SysUserProfileGatewayAdapter#findProfile，本方法只保留「拿资料 + 解析头像」。
            SysUserProfileGateway.SysUserProfile userProfile = sysUserProfileGateway.findProfile(key);
            if (userProfile != null) {
                String avatarOssId = userProfile.avatar();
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
                profile = new UserProfile(userProfile.nickName(), photo, userProfile.department(),
                        userProfile.company(), userProfile.post());
            }
        } catch (Exception e) {
            log.warn("[OpinionFrontendConverter] 查 sys_user 失败: key={}, err={}", key, e.getMessage());
        }
        // 20261015-chenweihua：只在查到资料时才写缓存。
        // 查不到时直接返回、不缓存失败结果，避免把一次瞬时查询失败固化成长时间不可用。
        // 容量控制已由 LinkedHashMap#removeEldestEntry 在上限处按 LRU 逐出，这里不再判 size。
        if (profile != null) {
            userProfileCache.put(cacheKey, new CachedProfile(profile,
                    System.currentTimeMillis() + USER_PROFILE_CACHE_TTL_MILLIS));
        }
        return profile;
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

package org.flowengine.okr.application.support;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;

import java.util.LinkedHashSet;
import java.util.Set;

/**
 * 目标参与人 / 抄送人名单（participant_json / cc_json）的解析器。
 *
 * <p>20261107-chenweihua：这两列存的是前端人员选择器产出的
 * {@code [{"id":"1900000000000000101","name":"张三"}]}。
 * 为什么单独抽一个类：参与人名单是「新建 KR」的写权限依据，
 * 权限判定必须只有一处解析口径——在 Controller、Service 各写一份，
 * 迟早出现「接口放行、服务拦截」或反过来的错位。
 *
 * <p><b>为什么解析失败返回空集合而不是抛异常</b>：名单是展示性字段，
 * 一行历史脏数据不应该让整条目标详情、整份列表打不开；
 * 空集合的语义就是「没有任何参与人」，权限随之收紧（只认负责人），
 * 宁可少放行也不误放行。
 */
public final class OkrPeopleJson {

    private static final ObjectMapper MAPPER = new ObjectMapper();

    private OkrPeopleJson() {
    }

    /**
     * 提取名单中的用户 id。
     *
     * <p>id 在前端按字符串承载（雪花 id 超出 JS 安全整数范围），
     * 这里对数字节点也做兼容：{@code asText()} 对数字节点会给出原文。
     *
     * @param json participant_json / cc_json 原文，可为 null
     * @return 去重后的用户 id；格式非法、非数组、空文本一律返回空集合
     */
    public static Set<Long> parseIds(String json) {
        if (json == null || json.isBlank()) {
            return Set.of();
        }
        try {
            JsonNode root = MAPPER.readTree(json);
            if (!root.isArray()) {
                return Set.of();
            }
            Set<Long> ids = new LinkedHashSet<>();
            for (JsonNode node : root) {
                String raw = node.path("id").asText("").trim();
                if (raw.isEmpty()) {
                    continue;
                }
                try {
                    ids.add(Long.valueOf(raw));
                } catch (NumberFormatException ignored) {
                    // 单个脏 id 只跳过这一项，不影响其余名单（见类注释的取舍）
                }
            }
            return ids;
        } catch (JsonProcessingException e) {
            return Set.of();
        }
    }

    /** 名单里是否包含指定用户 */
    public static boolean containsUser(String json, Long userId) {
        return userId != null && parseIds(json).contains(userId);
    }
}

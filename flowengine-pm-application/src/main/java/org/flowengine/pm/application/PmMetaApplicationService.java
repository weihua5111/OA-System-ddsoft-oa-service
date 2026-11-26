package org.flowengine.pm.application;

import lombok.RequiredArgsConstructor;
import org.flowengine.pm.domain.repository.PmUserDirectory;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 公共 meta 应用服务（20261127-chenweihua，契约 05 §30，B12）
 * <p>
 * users=轻量选人投影（上限 50，登录即可）；enums=前端下拉字典静态映射，
 * 取值与实体/迁移默认值对齐（priority P0–P3、status 四类别、work_type、subject、dep_type 等）。
 */
@Service
@RequiredArgsConstructor
public class PmMetaApplicationService {

    private final PmUserDirectory userDirectory;

    public List<Map<String, Object>> users(String keyword) {
        List<Map<String, Object>> out = new ArrayList<>();
        for (Map<String, Object> u : userDirectory.searchUsers(keyword)) {
            Map<String, Object> m = new LinkedHashMap<>();
            // 雪花 ID 出参字符串，防前端精度丢失
            m.put("userId", u.get("userId") == null ? null : String.valueOf(u.get("userId")));
            m.put("nickName", u.get("nickName"));
            m.put("deptName", u.get("deptName"));
            out.add(m);
        }
        return out;
    }

    public Map<String, Object> enums() {
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("priorities", dict("P0", "紧急", "P1", "高", "P2", "中", "P3", "低"));
        out.put("statusCategories", dict("todo", "待办", "doing", "进行中", "done", "已完成", "closed", "已关闭"));
        out.put("workTypes", dict("dev", "开发", "test", "测试", "meeting", "会议", "travel", "出差", "other", "其他"));
        out.put("costSubjects", dict("labor", "人工", "material", "材料", "outsource", "外包", "travel", "差旅", "other", "其他"));
        out.put("depTypes", dict("FS", "完成-开始", "SS", "开始-开始", "FF", "完成-完成", "SF", "开始-完成"));
        out.put("riskStrategies", dict("avoid", "规避", "mitigate", "减轻", "transfer", "转移", "accept", "接受"));
        out.put("riskLevels", dict("red", "红", "yellow", "黄", "green", "绿"));
        out.put("riskStatuses", dict("open", "开放", "occurred", "已发生", "closed", "已关闭"));
        out.put("changeStatuses", dict("pending", "待决议", "approved", "已通过", "rejected", "已驳回", "deferred", "暂缓"));
        out.put("projectStatuses", dict("draft", "草稿", "pending_review", "待评审", "reviewing", "评审中",
                "approved", "已立项", "rejected", "已驳回", "active", "进行中", "archived", "已归档", "cancelled", "已取消"));
        out.put("visibilities", dict("public", "公开", "private", "私有", "secret", "保密"));
        out.put("worklogStatuses", dict("draft", "草稿", "submitted", "待审批", "approved", "已通过", "rejected", "已驳回"));
        return out;
    }

    private List<Map<String, Object>> dict(String... pairs) {
        List<Map<String, Object>> out = new ArrayList<>();
        for (int i = 0; i + 1 < pairs.length; i += 2) {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("value", pairs[i]);
            m.put("label", pairs[i + 1]);
            out.add(m);
        }
        return out;
    }
}
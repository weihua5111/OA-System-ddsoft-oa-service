package org.flowengine.pm.domain.repository;

import java.util.List;
import java.util.Map;

/**
 * 轻量用户目录（20261127-chenweihua，契约 05 §30）
 * <p>
 * PM 模块不持有 sys_user 实体，跨模块选人只读投影：userId/nickName/deptName，上限 50。
 */
public interface PmUserDirectory {

    List<Map<String, Object>> searchUsers(String keyword);
}
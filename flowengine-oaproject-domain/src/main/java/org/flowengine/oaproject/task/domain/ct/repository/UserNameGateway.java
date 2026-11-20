package org.flowengine.oaproject.task.domain.ct.repository;

import java.util.Collection;
import java.util.Map;

/**
 * 20261116-chenweihua：用户姓名只读网关（ct 重构 T0-05/T0-06）
 * 姓名一律服务端解析（根治旧前端 pageSize=1000 全量缓存截断与客户端伪造姓名）。
 */
public interface UserNameGateway {

    /** userId → 昵称；取不到的 id 不在结果中（界面不得显示占位词） */
    Map<Long, String> namesOf(Collection<Long> userIds);
}
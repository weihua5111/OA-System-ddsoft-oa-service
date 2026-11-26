package org.flowengine.pm.domain.repository.impl;

import lombok.RequiredArgsConstructor;
import org.flowengine.infrastructure.pm.mapper.PmUserMapper;
import org.flowengine.pm.domain.repository.PmUserDirectory;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Map;

/** 轻量用户目录实现（20261127-chenweihua）：空白关键词视为不过滤，仍受 LIMIT 50 约束 */
@Repository
@RequiredArgsConstructor
public class PmUserDirectoryImpl implements PmUserDirectory {

    private final PmUserMapper mapper;

    @Override
    public List<Map<String, Object>> searchUsers(String keyword) {
        String kw = keyword == null || keyword.isBlank() ? null : keyword.trim();
        return mapper.searchUsers(kw);
    }
}
package org.flowengine.filemanager.infrastructure.filemanager.adapter;

import lombok.RequiredArgsConstructor;
import org.flowengine.filemanager.domain.model.filemanager.repository.FileShareUserRepository;
import org.flowengine.filemanager.infrastructure.filemanager.mapper.FeFileManagerShareUserMapper;
import org.springframework.stereotype.Component;

/**
 * 文件分享用户仓储适配器实现
 * 
 * 开发时间：2026-09-07
 * 作者：chenweihua
 * 职责：将领域模型转换为持久化模型，通过 Mapper 操作数据库
 */
@Component
@RequiredArgsConstructor
public class FileShareUserRepositoryAdapter implements FileShareUserRepository {

    private final FeFileManagerShareUserMapper shareUserMapper;

    @Override
    public int markRead(Long shareId, String userId) {
        return shareUserMapper.markRead(shareId, userId);
    }
}

package org.flowengine.filemanager.application.filemanager.service;

import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.filemanager.domain.model.filemanager.aggregate.FileTag;
import org.flowengine.filemanager.domain.model.filemanager.repository.FileTagRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 20261115-chenweihua：P2-08 文件标签字典服务。
 * 提供标签列表/新建/删除；文件与标签的关联沿用 fe_file_manager.tags 逗号串。
 */
@Slf4j
@Service
public class FileTagService {

    private final FileTagRepository tagRepository;

    public FileTagService(FileTagRepository tagRepository) {
        this.tagRepository = tagRepository;
    }

    public List<FileTag> list() {
        return tagRepository.listAll();
    }

    @Transactional(rollbackFor = Exception.class)
    public FileTag create(String tagName, String color, String userId) {
        if (tagName == null || tagName.isBlank()) {
            throw new ServiceException("标签名不能为空");
        }
        String name = tagName.trim();
        if (tagRepository.findByName(name).isPresent()) {
            throw new ServiceException("标签已存在");
        }
        FileTag tag = FileTag.builder()
                .tagName(name)
                .color(color)
                .createBy(userId)
                .createTime(LocalDateTime.now())
                .build();
        return tagRepository.save(tag);
    }

    @Transactional(rollbackFor = Exception.class)
    public void delete(Long id) {
        tagRepository.deleteById(id);
    }
}
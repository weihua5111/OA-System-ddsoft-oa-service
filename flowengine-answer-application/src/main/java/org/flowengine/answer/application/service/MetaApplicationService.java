package org.flowengine.answer.application.service;

import lombok.RequiredArgsConstructor;
import org.flowengine.answer.domain.entity.QaCategory;
import org.flowengine.answer.domain.entity.QaTag;
import org.flowengine.answer.domain.repository.CategoryRepository;
import org.flowengine.answer.domain.repository.TagRepository;
import org.springframework.stereotype.Service;

import java.util.List;

/**
 * 问答元数据应用服务（Task 10，设计书 §4.3 MetaController）。
 * 20261126-chenweihua：只读转发仓储端口（ArchUnit R4 零 *Mapper），无事务无校验——
 * 启用分类（发布问题下拉）与热门标签前 20（广场标签云）都是登录即可读的元数据。
 */
@Service
@RequiredArgsConstructor
public class MetaApplicationService {

    private final CategoryRepository categoryRepository;
    private final TagRepository tagRepository;

    /** 热门标签条数（brief：前 20） */
    private static final int HOT_TAG_LIMIT = 20;

    /** 启用分类（status='0'），sort 升序 */
    public List<QaCategory> enabledCategories() {
        return categoryRepository.selectEnabled();
    }

    /** 热门标签：use_count 降序前 20 */
    public List<QaTag> hotTags() {
        return tagRepository.selectHot(HOT_TAG_LIMIT);
    }
}

package org.flowengine.infrastructure.im.repository;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import lombok.RequiredArgsConstructor;
import org.flowengine.im.domain.repository.ImAutoWelcomeWordRepository;
import org.flowengine.infrastructure.im.mapper.ImAutoWelcomeMapper;
import org.flowengine.infrastructure.im.po.ImAutoWelcomePO;
import org.springframework.stereotype.Repository;

import java.util.List;

/**
 * IM 自动欢迎语查询适配器（PostgreSQL / MyBatis → im_auto_welcome）。
 *
 * <p>20261212 R6-7：自 ImAutoWelcomeService 的 Mapper 直连原样平移
 * （userId + welcomeType + isOpen=1 + LIMIT 1，空列表返回 null、否则取首行 welcomeWord），
 * 查询口径零改动。</p>
 */
@Repository
@RequiredArgsConstructor
public class ImAutoWelcomeWordRepositoryImpl implements ImAutoWelcomeWordRepository {

    private final ImAutoWelcomeMapper welcomeMapper;

    @Override
    public String findWelcomeWord(String userId, String welcomeType) {
        List<ImAutoWelcomePO> list = welcomeMapper.selectList(
            new LambdaQueryWrapper<ImAutoWelcomePO>()
                .eq(ImAutoWelcomePO::getUserId, userId)
                .eq(ImAutoWelcomePO::getWelcomeType, welcomeType)
                .eq(ImAutoWelcomePO::getIsOpen, 1)
                .last("LIMIT 1")
        );
        if (list.isEmpty()) {
            return null;
        }
        return list.get(0).getWelcomeWord();
    }
}
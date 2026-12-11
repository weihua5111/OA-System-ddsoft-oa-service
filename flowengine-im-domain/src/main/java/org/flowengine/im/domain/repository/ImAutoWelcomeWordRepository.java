package org.flowengine.im.domain.repository;

/**
 * IM 自动欢迎语查询端口（im_auto_welcome）。
 *
 * <p>20261212 R6-7：自 ImAutoWelcomeService 的 Mapper 直连抽出，
 * 方法集取应用层实际调用最小子集。与 api 模块既有的 ImAutoWelcomeRepository
 * （按 triggerType/isEnabled 过滤）口径刻意不同：本端口沿用应用层原有的
 * userId + welcomeType + isOpen 口径，原样平移，两者不可互换。</p>
 */
public interface ImAutoWelcomeWordRepository {

    /**
     * 取指定用户、指定欢迎类型的首条启用欢迎语。
     *
     * @param userId 用户 ID
     * @param welcomeType 欢迎类型（"first" / "friend"）
     * @return 首条欢迎语；无启用配置时返回 null
     */
    String findWelcomeWord(String userId, String welcomeType);
}
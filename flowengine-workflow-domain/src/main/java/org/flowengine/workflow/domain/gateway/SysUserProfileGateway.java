package org.flowengine.workflow.domain.gateway;

import java.util.List;
import java.util.Map;

/**
 * 系统用户资料网关（domain 端口）。
 *
 * <p><b>为什么存在</b>：架构红线 R4 规定「application 层不得依赖 infrastructure 层」。
 * {@code OpinionFrontendConverter} 原先直接注入 {@code JdbcTemplate} 查 {@code sys_user}
 * （含 user_id/user_name 双列兜底、department_name/dept_name 回落等查询细节），
 * 把「怎么查」泄漏进了应用层。本端口只暴露「按 key 拿一份用户资料」这一领域语义，
 * 查询细节由 infrastructure 适配器负责。
 *
 * <p><b>key 的语义</b>：调用方传入的可能是数值型 userId，也可能是登录名，甚至形如
 * {@code "xxx:123"} 的复合串。适配器内部负责剥离前缀、判定数字形态，并自动做
 * user_id / user_name 双列查找 —— 这些属于「查询策略」，不该由调用方关心。
 *
 * <p><b>为什么用 record 而非实体</b>：本端口调用方只需要昵称、头像、部门三个标量，
 * 引入 {@code SysUser} 实体会把大量无关字段与 ORM 语义带进应用层。
 *
 * @author chenweihua
 * @since JDK 25
 */
public interface SysUserProfileGateway {

    /**
     * 用户资料的扁平视图。
     *
     * @param nickName   昵称（sys_user.nick_name）
     * @param avatar     头像字段原值（sys_user.avatar，通常是 ossId，也可能是直链 URL；
     *                   转 URL 由调用方结合 OSS 服务完成，本端口不做转换）
     * @param department 部门名（优先 sys_dept.dept_name —— sys_user.department_name 实测为空串）
     * @param userName   登录名（sys_user.user_name）。20261015-P1-7b 补充：
     *                   「申请人」这类列在昵称为空时需要回落显示登录名，缺了这一列
     *                   调用方只能退化成显示 userId 数字串
     * @param company    所属公司名（20261110 补充：部门树顶层节点名，即 sys_dept 祖先链第一个非 0 节点）
     * @param post       职位/岗位名（20261110 补充：sys_user_post → sys_post.post_name，取排序最靠前的一条）
     */
    record SysUserProfile(String nickName, String avatar, String department, String userName,
                          String company, String post) {
    }

    /**
     * 按 key 查用户资料。
     *
     * <p>查询规则：key 若为纯数字则先按 {@code user_id} 查，查不到再按 {@code user_name} 兜底；
     * 非数字则直接按 {@code user_name} 查。仅返回未删除用户。
     *
     * @param key 用户标识（数值 userId / 登录名 / 带前缀的复合串）
     * @return 用户资料；查不到返回 {@code null}
     */
    SysUserProfile findProfile(String key);

    /**
     * 按 userId 查昵称。
     *
     * <p>与 {@link #findProfile(String)} 的区别有二：
     * <ol>
     *   <li>只取 {@code nick_name} 一个字段，供「意见必须显示真实姓名」这类兜底场景使用；</li>
     *   <li>兜底查 {@code user_name} 列时用的是**原始入参**（不剥 {@code "sys_user:"} 前缀），
     *       与原实现保持一致 —— 带前缀的串本身也可能是合法的 user_name。</li>
     * </ol>
     *
     * @param userId 用户标识（纯数字 / {@code "sys_user:1"} 形态 / 登录名）
     * @return 昵称；查不到返回 {@code null}
     */
    String findNickName(String userId);

    /**
     * 按 userId 查真实姓名（昵称为空时回落登录名）。
     *
     * <p>与 {@link #findNickName(String)} 的差别：后者只取 {@code nick_name}，空值即返回 null；
     * 本方法在 {@code nick_name} 为空时继续回落到 {@code user_name}，供前端「申请人」这类
     * 必须显示一个可读姓名的列使用 —— 调用方拿不到名字时通常会退化成显示 userId 数字串。
     *
     * <p>查询策略与 {@link #findNickName(String)} 完全一致（数字先查 user_id，再以原始入参
     * 查 user_name），仅多一层字段回落。
     *
     * @param userId 用户标识（纯数字 / 登录名）
     * @return 昵称或登录名；查不到返回 {@code null}
     */
    String findRealName(String userId);

    /**
     * 按一批 userId 批量查真实姓名（避免逐条查询形成 N+1）。
     *
     * <p><b>为什么需要批量版</b>：{@code /workflow/task/all} 这类接口会把五路列表合并后
     * 逐条补发起人姓名，列表长度可达数百；逐条走 {@link #findRealName(String)} 就是数百次
     * 单行查询。本方法一次下发 {@code IN} 查询后由适配器建映射，调用方按 userId 取值。
     *
     * <p>口径：与 {@link #findRealName(String)} 相同 —— {@code nick_name} 优先，
     * 为空回落 {@code user_name}；仅返回未删除用户。查不到的 key 不出现在结果集里，
     * 由调用方自行决定兜底展示（通常是回落显示 userId 原值）。
     *
     * @param userIds 用户标识列表，允许为 null 或空（此时返回空 Map，不下发 SQL）
     * @return userId → 真实姓名；未命中的 key 不包含在内
     */
    Map<String, String> findRealNames(List<String> userIds);
}

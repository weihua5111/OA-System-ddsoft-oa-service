package org.flowengine.workflow.web.support;

import cn.dev33.satoken.exception.NotLoginException;
import cn.dev33.satoken.stp.StpUtil;
import org.flowengine.common.satoken.utils.LoginHelper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * 「当前登录人」身份解析统一入口。
 *
 * <p><b>20261017-chenweihua-安全加固（N-05，审计报告 P0）</b>
 *
 * <p><b>背景</b>：workflow 模块的对外接口历史上普遍带一个名为 {@code me} 的查询/请求参数，
 * 用法是 {@code if (me == null || me.isBlank()) me = ...;}，即「前端传了就用前端的，
 * 没传才取登录态」。这等于把**操作人身份交给了客户端**：
 * 攻击者对任意 {@code taskId} 传 {@code me=<真实审批人ID>}，即可冒充该审批人通过办理人校验，
 * 并在 {@code fe_wf_opinion} / {@code fe_wf_operate_log} 里留下合法审批人的姓名与 ID，审计链被污染。
 *
 * <p><b>处置口径</b>：身份<b>只</b>从登录态取，客户端传什么都不采信。
 * 本类提供唯一入口，避免各 Controller 再各写一遍判断而漏改。
 *
 * <p><b>取的是 userId 而不是 loginId —— 这一条最容易踩错</b>：
 * 本项目所有登录方式（{@code PasswordAuthStrategy} 等）落库时都是
 * {@code StpUtil.login(loginUser.getLoginId(), model)}，而
 * {@link LoginUser#getLoginId()} 返回的是 {@code userType + ":" + userId}
 * （形如 {@code sys_user:1001}）。而 {@code fe_wf_inst_info.starter}、{@code create_by}、
 * {@code fe_wf_operate_log.operator} 这些业务列里存的是<b>裸 userId</b>（{@code 1001}），
 * 读取时一律用 {@code eq(starter, userId)} 精确匹配。
 * 所以这里必须走 {@link LoginHelper#getUserIdStr()}（它已负责从 Extra 或 loginId 里解析出裸 userId），
 * <b>不能</b>直接用 {@code StpUtil.getLoginIdAsString()}——那会拿到带 {@code "sys_user:"} 前缀的值，
 * 造成 {@code WHERE starter = 'sys_user:1001'} 恒不命中、待办/已办/我的申请等列表全部查不到数据，
 * 且写操作会把错误值落进业务表。
 *
 * <p><b>为什么保留原 {@code me} 形参不删</b>：这些接口被前端 {@code oa-web} 以 query/body 参数
 * 携带 {@code me} 调用（{@code me?: string}）。删形参会牵动十余个 Controller 的签名与前端类型，
 * 属于高风险大改；而只要取值不再采信，形参留着也无害（Spring 会忽略未声明的多余参数）。
 * 因此本轮<b>保留形参但一律忽略其值</b>。
 *
 * @author chenweihua
 */
public final class CurrentUser {

    private static final Logger log = LoggerFactory.getLogger(CurrentUser.class);

    private CurrentUser() {
    }

    /**
     * 取当前登录人的用户 ID（裸 userId，与业务表里存的口径一致）；未登录直接抛
     * {@link NotLoginException}（由全局异常处理器转 401）。
     *
     * <p>不做「取不到就返回空/返回入参」的兜底 —— 那正是本次要消除的失败模式：
     * 兜底会让身份在异常路径上退化成客户端可控值。
     *
     * @param ignoredClientValue 原 {@code me}/{@code userId} 入参，仅为让调用处
     *                           {@code me = CurrentUser.id(me)} 读起来顺，<b>不参与</b>身份判定
     * @return 当前登录人的用户 ID（字符串形式）
     * @throws NotLoginException 未登录，或登录态里解析不出 userId
     */
    public static String id(String ignoredClientValue) {
        String userId = LoginHelper.getUserIdStr();
        if (userId != null && !userId.isBlank()) {
            return userId;
        }
        // getUserIdStr() 为空有两种情况：根本没登录，或登录态里既没有 Extra 也没有可解析的
        // "userType:userId"。后者先调一次 getLoginIdAsString() 触发 Sa-Token 自身的登录态校验，
        // 让异常语义与其它接口一致（抛 NotLoginException 而不是静默当空处理）。
        log.warn("[CurrentUser] 登录态中解析不到 userId，拒绝以客户端传入的身份继续");
        StpUtil.getLoginIdAsString();
        throw new NotLoginException("当前登录人无法确定", StpUtil.getLoginType(), NotLoginException.NOT_TOKEN);
    }

    /**
     * 无参版本，供不需要承接旧形参的新代码使用。
     */
    public static String id() {
        return id(null);
    }
}
